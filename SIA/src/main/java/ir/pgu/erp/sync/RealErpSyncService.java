package ir.pgu.erp.sync;

import ir.pgu.academic.model.AcademicTerm;
import ir.pgu.academic.model.StudentAcademicSummary;
import ir.pgu.academic.repository.AcademicTermRepository;
import ir.pgu.academic.repository.StudentAcademicSummaryRepository;
import ir.pgu.course.model.Course;
import ir.pgu.course.model.CourseAlias;
import ir.pgu.course.repository.CourseAliasRepository;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.erp.client.ErpClient;
import ir.pgu.erp.client.ErpWorkbook;
import ir.pgu.erp.parser.*;
import ir.pgu.instructor.model.Instructor;
import ir.pgu.instructor.repository.InstructorRepository;
import ir.pgu.profile.model.AcademicStatus;
import ir.pgu.profile.model.EnrolledCourse;
import ir.pgu.profile.model.StudentProfile;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.profile.repository.StudentProfileRepository;
import ir.pgu.sync.service.ErpSyncService;
import ir.pgu.user.model.User;
import ir.pgu.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.*;

import static ir.pgu.erp.parser.TextNormalizer.normalize;

/**
 * همگام‌سازی واقعی ERP. نمره هیچ‌جا خوانده یا ذخیره نمی‌شود.
 * ابتدا همه‌چیز دریافت و Parse می‌شود؛ فقط اگر موفق بود، در یک transaction نوشته می‌شود.
 */
@Slf4j
@Primary
@Service("realErpSyncService")
@RequiredArgsConstructor
public class RealErpSyncService implements ErpSyncService {

    private final ErpClient erpClient;
    private final TransactionTemplate tx;
    private final CourseRepository courseRepo;
    private final CourseAliasRepository aliasRepo;
    private final InstructorRepository instructorRepo;
    private final EnrolledCourseRepository enrolledRepo;
    private final StudentProfileRepository profileRepo;
    private final UserRepository userRepo;
    private final AcademicTermRepository termRepo;
    private final StudentAcademicSummaryRepository summaryRepo;

    @Override
    public void sync(User user, String password) {
        // نام کاربری ERP همان شماره دانشجویی است (از آزمایش‌های ورود)
        ErpWorkbook wb = erpClient.fetchWorkbook(user.getStudentNumber(), password);

        List<TermCourseRow> rows = new TermCoursesParser().parse(wb.lectureHtml());
        List<ScheduleRow> schedule = new SchedulePickParser().parse(wb.vahedHtml());
        WorkbookSummary summary = new WorkbookSummaryParser().parse(wb.stdTermHtml());

        if (rows.isEmpty()) {
            throw new ErpParseException("جدول دروس ERP خالی بود؛ سوابق قبلی دست‌نخورده ماند.");
        }

        Long userId = user.getId();
        tx.executeWithoutResult(s -> persist(userId, rows, schedule, summary));
        log.info("ERP sync finished for userId={} ({} course rows, {} terms)",
                userId, rows.size(), summary.terms().size());
    }

    // ---------------------------------------------------------------

    private void persist(Long userId, List<TermCourseRow> rows,
                         List<ScheduleRow> schedule, WorkbookSummary summary) {

        User userRef = userRepo.getReferenceById(userId);

        // پروفایل دانشجو + معدل کل رسمی
        StudentProfile profile = profileRepo.findByUserId(userId).orElseGet(() -> {
            StudentProfile p = new StudentProfile();
            p.setUser(userRef);
            return p;
        });
        if (summary.cumulativeGpa() != null) {
            profile.setGpa(summary.cumulativeGpa().doubleValue());
        }
        profile = profileRepo.save(profile);

        // ایندکس‌های درس و استاد
        Map<String, Course> byCode = new HashMap<>();
        Map<String, Course> byTitle = new HashMap<>();
        for (Course c : courseRepo.findAll()) {
            if (c.getCode() != null) byCode.put(c.getCode(), c);
            byTitle.putIfAbsent(courseTitle(c.getTitle()), c);
        }
        Map<String, Course> byAlias = new HashMap<>();
        for (CourseAlias a : aliasRepo.findAll()) {
            byAlias.put(a.getCode(), a.getCourse());
        }
        Map<String, Instructor> instructors = new HashMap<>();
        for (Instructor i : instructorRepo.findAll()) {
            instructors.putIfAbsent(normalize(i.getName()), i);
        }

        // برنامه‌ی هر (ترم + نام درس)
        Map<String, ScheduleRow> scheduleByKey = new HashMap<>();
        for (ScheduleRow s : schedule) {
            scheduleByKey.putIfAbsent(s.term() + "|" + courseTitle(s.courseName()), s);
        }

        // 1) هر ردیف را به یک Course وصل کن و بر اساس Course گروه‌بندی کن
        Map<Long, Course> courseById = new LinkedHashMap<>();
        Map<Long, List<TermCourseRow>> rowsByCourse = new LinkedHashMap<>();
        for (TermCourseRow r : rows) {
            Course c = matchCourse(r, byCode, byAlias, byTitle);
            courseById.putIfAbsent(c.getId(), c);
            rowsByCourse.computeIfAbsent(c.getId(), k -> new ArrayList<>()).add(r);
        }

        // 2) وضعیت و ذخیره‌ی EnrolledCourse (یک ردیف به‌ازای هر درس: جدیدترین ترم)
        String currentTerm = CourseStatusResolver.currentTerm(rows).orElseThrow();
        Map<Long, EnrolledCourse> existing = new HashMap<>();
        for (EnrolledCourse e : enrolledRepo.findByStudentId(profile.getId())) {
            existing.put(e.getCourse().getId(), e);
        }

        for (Map.Entry<Long, List<TermCourseRow>> en : rowsByCourse.entrySet()) {
            Course course = courseById.get(en.getKey());
            List<TermCourseRow> list = en.getValue();

            AcademicStatus status = CourseStatusResolver.resolve(list, currentTerm);
            TermCourseRow latest = CourseStatusResolver.latestRow(list);
            ScheduleRow sched = scheduleByKey.get(latest.term() + "|" + courseTitle(latest.courseName()));

            EnrolledCourse e = existing.get(course.getId());
            if (e == null) {
                e = new EnrolledCourse();
                e.setStudent(profile);
                e.setCourse(course);
                e.setMembershipStatus("عضو فعال");
            }
            e.setAcademicStatus(status);
            e.setTerm(latest.term());
            if (sched != null) {
                e.setGroupNo(sched.groupNo());
                e.setInstructorName(sched.instructorName());
                e.setDeliveryMode(sched.deliveryMode());
                e.setScheduleText(sched.scheduleText());
                upsertInstructor(sched.instructorName(), instructors);
            }
            enrolledRepo.save(e);
        }

        // 3) آمار ترم‌ها
        Map<String, AcademicTerm> termByCode = new HashMap<>();
        for (AcademicTerm t : termRepo.findByUserIdOrderByTermCodeAsc(userId)) {
            termByCode.put(t.getTermCode(), t);
        }
        for (TermSummaryRow r : summary.terms()) {
            AcademicTerm t = termByCode.getOrDefault(r.term(), new AcademicTerm());
            t.setUser(userRef);
            t.setTermCode(r.term());
            t.setSummer(r.isSummer());
            t.setSelectedUnits(r.selectedUnits());
            t.setPassedUnits(r.passedUnits());
            t.setFailedUnits(r.failedUnits());
            t.setEffectiveUnits(r.effectiveUnits());
            t.setGpa(r.termGpa());
            t.setAnnualGpa(r.annualGpa());
            t.setCumulativeGpa(r.cumulativeGpa());
            termRepo.save(t);
        }

        // 4) معدل کل و واحد گذرانده
        StudentAcademicSummary sum = summaryRepo.findByUserId(userId).orElseGet(() -> {
            StudentAcademicSummary s = new StudentAcademicSummary();
            s.setUser(userRef);
            return s;
        });
        sum.setTotalPassedUnits(summary.totalPassedUnits());
        sum.setTotalSelectedUnits(summary.totalSelectedUnits());
        sum.setCumulativeGpa(summary.cumulativeGpa());
        sum.setSyncedAt(LocalDateTime.now());
        summaryRepo.save(sum);
    }

    static String courseTitle(String raw) {
        String title = normalize(raw);
        return switch (title.replace(" ", "")) {
            case "تحلیلوطراحینرمافزار2", "مهندسینرمافزار" -> "مهندسی نرم افزار";
            case "تحلیلوطراحینرمافزار", "تحلیلوطراحینرمافزار1" -> "تحلیل و طراحی نرم افزار";
            case "اندیشهاسلامی1", "اندیشهاسلامی1(مبدأومعاد)", "اندیشهاسلامی1(مبداومعاد)" -> "اندیشه اسلامی 1 (مبدأ و معاد)";
            case "اندیشهاسلامی2", "اندیشهاسلامی2(نبوتوامامت)" -> "اندیشه اسلامی 2 (نبوت و امامت)";
            case "تفسیرموضوعینهجالبلاغه" -> "تفسیر موضوعی نهج البلاغه";
            default -> title;
        };
    }

    /** کد دقیق، CourseAlias، نام نرمال‌شده، ساخت درس جدید. */
    private Course matchCourse(TermCourseRow r, Map<String, Course> byCode,
                               Map<String, Course> byAlias, Map<String, Course> byTitle) {
        String title = courseTitle(r.courseName());

        if (r.courseCode() == null || r.courseCode().isBlank() || title.isBlank())
            throw new IllegalStateException("کد یا عنوان درس ERP ناقص است.");
        if ("110711306".equals(r.courseCode()) && "مهندسی نرم افزار".equals(title))
            throw new IllegalStateException("تعارض کد درس تحلیل و طراحی با مهندسی نرم افزار.");
        Course c = byCode.get(r.courseCode());
        if (c != null) {
            // عنوان ERP روی عنوان seed نوشته می‌شود
            boolean changed = false;
            if (!title.equals(courseTitle(c.getTitle()))) { c.setTitle(title); changed = true; }
            if (r.totalUnits() > 0 && !Objects.equals(c.getUnits(), r.totalUnits())) {
                c.setUnits(r.totalUnits()); changed = true;
            }
            return changed ? courseRepo.save(c) : c;
        }

        c = byAlias.get(r.courseCode());
        if (c != null) return c;

        c = byTitle.get(title);
        if (c != null) {
            if (c.getCode() == null) {
                if (r.totalUnits() > 0 && !Objects.equals(c.getUnits(), r.totalUnits()))
                    throw new IllegalStateException("تعداد واحد درس با چارت یکسان نیست.");
                c.setCode(r.courseCode());
                byCode.put(r.courseCode(), c);
                return courseRepo.save(c);
            }
            // کد ERP متفاوت است؛ برای دفعه‌ی بعد alias ذخیره شود
            CourseAlias a = new CourseAlias();
            a.setCourse(c);
            a.setCode(r.courseCode());
            aliasRepo.save(a);
            byAlias.put(r.courseCode(), c);
            return c;
        }

        Course created = new Course();
        created.setCode(r.courseCode());
        created.setTitle(title);
        created.setUnits(r.totalUnits());
        created.setIsEnrolled(false);
        created = courseRepo.save(created);
        byCode.put(created.getCode(), created);
        byTitle.put(title, created);
        return created;
    }

    private void upsertInstructor(String name, Map<String, Instructor> cache) {
        String key = normalize(name);
        if (key.isBlank() || cache.containsKey(key)) return;
        Instructor i = new Instructor();
        i.setName(key);
        cache.put(key, instructorRepo.save(i));
    }
}