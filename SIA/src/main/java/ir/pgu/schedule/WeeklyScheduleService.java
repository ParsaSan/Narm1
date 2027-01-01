package ir.pgu.schedule;

import ir.pgu.erp.parser.ScheduleSession;
import ir.pgu.profile.model.AcademicStatus;
import ir.pgu.profile.model.EnrolledCourse;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.user.model.User;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class WeeklyScheduleService {
    private final EnrolledCourseRepository repository;
    private static final List<String> DAYS = List.of("شنبه","یکشنبه","دوشنبه","سه‌شنبه","چهارشنبه","پنجشنبه","جمعه");
    private static final ZoneId ZONE = ZoneId.of("Asia/Tehran");

    public record Subject(Long courseId, String title, String term, String groupNo,
                          String instructorName, String deliveryMode) {}
    public record Session(Subject course, String start, String end, String location, boolean conflict) {}
    public record Day(String day, boolean today, List<Session> sessions) {}
    public record Pending(Subject course, String rawText, String reason) {}
    public record Week(String date, String timeZone, int courseCount, int sessionCount,
                       List<Day> days, List<Pending> unscheduled) {}
    private record Slot(Subject course, ScheduleSession time) {}

    @Transactional(readOnly = true)
    public Week forUser(User user) {
        if (user == null || user.getId() == null)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "ورود الزامی است.");
        return build(repository.findByStudentUserIdAndAcademicStatusIn(
                user.getId(), List.of(AcademicStatus.CURRENT)), LocalDate.now(ZONE));
    }

    static Week build(List<EnrolledCourse> entries, LocalDate date) {
        var slots = new LinkedHashSet<Slot>();
        var missing = new LinkedHashSet<Pending>();
        var courses = new HashSet<Long>();
        for (var e : entries) {
            if (e.getAcademicStatus() != AcademicStatus.CURRENT) continue;
            var c = e.getCourse();
            var subject = new Subject(c.getId(), c.getTitle(), e.getTerm(), e.getGroupNo(),
                    e.getInstructorName(), e.getDeliveryMode());
            courses.add(c.getId());
            boolean empty = true;
            for (String part : Objects.toString(e.getScheduleText(), "").split("\\*\\*")) {
                if (part.isBlank()) continue;
                empty = false;
                var parsed = ScheduleSession.parse(part);
                if (parsed.isEmpty() || !DAYS.contains(parsed.get(0).day()))
                    missing.add(new Pending(subject, part.strip(), "UNPARSED"));
                else slots.add(new Slot(subject, parsed.get(0)));
            }
            if (empty) missing.add(new Pending(subject, "", "MISSING"));
        }
        var days = new ArrayList<Day>();
        int today = (date.getDayOfWeek().getValue() + 1) % 7;
        for (String day : DAYS) {
            var daily = slots.stream().filter(s -> day.equals(s.time.day()))
                    .sorted(Comparator.comparing((Slot s) -> s.time.start())
                    .thenComparing(s -> s.time.end()).thenComparing(s -> s.course.courseId())).toList();
            var sessions = daily.stream().map(s -> {
                boolean conflict = daily.stream().anyMatch(other -> !other.equals(s)
                        && s.time.start().isBefore(other.time.end())
                        && other.time.start().isBefore(s.time.end()));
                return new Session(s.course, s.time.start().toString(), s.time.end().toString(),
                        s.time.place(), conflict);
            }).toList();
            days.add(new Day(day, DAYS.get(today).equals(day), sessions));
        }
        return new Week(date.toString(), ZONE.getId(), courses.size(), slots.size(),
                List.copyOf(days), List.copyOf(missing));
    }
}
