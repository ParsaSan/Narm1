package ir.pgu.curriculum;

import ir.pgu.user.model.Role;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@Service
@RequiredArgsConstructor
public class CurriculumService {
    private final JdbcTemplate db;

    public record Course(long id, String ref, String title, int units, String kind, String family,
                         String academicStatus) {
        boolean passed() { return "PASSED".equals(academicStatus); }
        boolean current() { return "CURRENT".equals(academicStatus); }
        boolean religion() { return family != null; }
    }

    public record Slot(String slot, int semester, String title, int units, String ref,
                       String family, Integer minPassed) {
        boolean accepts(Course c) {
            return ref != null ? ref.equals(c.ref) : family != null && family.equals(c.family);
        }
    }

    public record Requirement(String kind, long courseId, String title, boolean satisfied) {}
    public record Option(Course course, boolean selected, boolean eligible, List<String> reasons,
                         List<Requirement> requirements, String creditedSlot) {}
    public record Place(Slot slot, Long assignedCourseId, List<Long> options) {}
    public record Chart(int totalUnits, int passedUnits, int currentUnits, int remainingUnits, int unmappedUnits,
                        double progressPercent, boolean selectionValid, List<Place> slots,
                        List<Option> courses, List<String> warnings) {}
    private record Edge(String ref, String required, String kind) {}

    @Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
    public Chart chart(User user, String selected) {
        if (user == null || user.getId() == null)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "ورود الزامی است.");
        if (user.getRole() != Role.STUDENT)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "چارت برای دانشجو در دسترس است.");
        var profiles = db.queryForList("select id from student_profiles where user_id=?", Long.class, user.getId());
        if (profiles.size() != 1)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "پروفایل دانشجویی را بررسی کنید.");

        var courses = db.query("""
            select c.id,k.ref,c.title,c.units,k.kind,k.family,
                   case when e.course_id is null then 'NOT_TAKEN'
                        else coalesce(e.academic_status,'UNKNOWN') end
            from sia1403_catalog k join courses c on c.id=k.course_id
            left join profile_enrolled_courses e on e.course_id=c.id and e.student_id=?
            order by k.ref
            """, (r,n) -> new Course(r.getLong(1),r.getString(2),r.getString(3),r.getInt(4),
                r.getString(5),r.getString(6),r.getString(7)), profiles.getFirst());
        var slots = db.query("""
            select slot,semester,title,units,ref,family,min_passed
            from sia1403_slots order by semester,slot
            """, (r,n) -> new Slot(r.getString(1),r.getInt(2),r.getString(3),r.getInt(4),
                r.getString(5),r.getString(6),r.getObject(7,Integer.class)));
        var edges = db.query("select ref,required_ref,kind from sia1403_dependencies order by ref,required_ref",
                (r,n) -> new Edge(r.getString(1),r.getString(2),r.getString(3)));
        var byRef = new HashMap<String,Course>();
        for (var c : courses) byRef.put(c.ref,c);
        if (courses.size()!=76 || byRef.size()!=76 || slots.size()!=60 ||
                slots.stream().mapToInt(Slot::units).sum()!=143 ||
                edges.stream().filter(e -> e.kind.equals("pre")).count()!=49 ||
                edges.stream().filter(e -> e.kind.equals("co")).count()!=2)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "داده‌های چارت ۱۴۰۳ را بررسی کنید.");

        var requested = parse(selected,courses);
        var warnings = new ArrayList<String>();
        var assigned = new HashMap<Long,String>();
        var places = new ArrayList<Place>();
        int passed=0, current=0, total=0;
        // Allocate completed courses before current ones, consuming each course at most once.
        for (var s : slots) {
            total += s.units;
            var options = courses.stream().filter(s::accepts).toList();
            var match = options.stream().filter(c -> !assigned.containsKey(c.id))
                    .filter(c -> c.passed() || c.current())
                    .filter(c -> c.units == s.units)
                    .min(Comparator.comparing(Course::current)).orElse(null);
            if (match != null) {
                assigned.put(match.id,s.slot);
                if (match.passed()) passed += s.units;
                else current += s.units;
            }
            places.add(new Place(s, match == null ? null : match.id,
                    options.stream().map(Course::id).toList()));
        }
        long active = courses.stream().filter(Course::religion).filter(Course::current).count();
        if (active > 1) warnings.add("بیش از یک درس معارف جاری ثبت شده است.");
        var result = new ArrayList<Option>();
        for (var c : courses) {
            var reasons = new ArrayList<String>();
            var requirements = new ArrayList<Requirement>();
            boolean chosen = requested.contains(c.id);
            if (c.passed()) reasons.add("قبلاً گذرانده شده است.");
            else if (c.current()) reasons.add("در ترم جاری اخذ شده است.");
            else if (!Set.of("NOT_TAKEN","FAILED").contains(c.academicStatus))
                reasons.add("وضعیت آموزشی نیاز به بررسی دارد.");
            if ((c.passed() || c.current()) && !assigned.containsKey(c.id))
                warnings.add(c.title + " در جمع واحدهای چارت محاسبه نشد.");
            if (c.kind.equals("public_optional"))
                reasons.add("جایگزینی درس عمومی اختیاری نیاز به تأیید آموزش دارد.");
            if (c.kind.equals("conditional") && !c.passed() && !c.current())
                reasons.add("ارائه این درس در گروه تاریخ و تمدن نیاز به تأیید آموزش دارد.");
            if (c.religion()) {
                if (active > 0 || courses.stream().anyMatch(x -> x.religion() && x.id!=c.id && requested.contains(x.id)))
                    reasons.add("در هر ترم فقط یک درس معارف مجاز است.");
                if (places.stream().noneMatch(p -> p.slot.accepts(c) && p.assignedCourseId==null))
                    reasons.add("سهم گروه «"+c.family+"» تکمیل شده است.");
            }
            for (var s : slots)
                if (s.accepts(c) && s.minPassed!=null && passed<s.minPassed)
                    reasons.add("حداقل "+s.minPassed+" واحد گذرانده لازم است.");
            for (var e : edges) {
                if (!e.ref.equals(c.ref)) continue;
                var other = byRef.get(e.required);
                boolean co = e.kind.equals("co");
                boolean met = other.passed() || (co && (other.current() || requested.contains(other.id)));
                requirements.add(new Requirement(e.kind,other.id,other.title,met));
                if (!met) reasons.add((co ? "هم‌نیاز «" : "پیش‌نیاز «")+other.title+"» تأمین نشده است.");
            }
            result.add(new Option(c,chosen,reasons.isEmpty(),reasons,requirements,assigned.get(c.id)));
        }
        int unmapped = places.stream().filter(p -> p.options.isEmpty()).mapToInt(p -> p.slot.units).sum();
        if (unmapped > 0) warnings.add(unmapped + " واحد بدون تطبیق در کاتالوگ است و نیاز به بررسی آموزش دارد.");
        boolean valid = result.stream().filter(Option::selected).allMatch(Option::eligible);
        return new Chart(total,passed,current,total-passed,unmapped,Math.round(10000.0*passed/total)/100.0,
                valid,places,result,warnings);
    }

    private static Set<Long> parse(String value, List<Course> courses) {
        Set<Long> ids = new HashSet<>();
        if (value.isBlank()) return ids;
        try {
            for (String token : value.split(",",-1)) {
                long id = Long.parseLong(token.trim());
                if (!ids.add(id) || courses.stream().noneMatch(c -> c.id==id))
                    throw new NumberFormatException();
            }
        } catch (NumberFormatException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"شناسه درس نامعتبر یا تکراری است.");
        }
        return ids;
    }
}
