package ir.pgu.schedule;

import ir.pgu.course.model.Course;
import ir.pgu.profile.model.*;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.user.model.User;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class WeeklyScheduleTest {
    private static final LocalDate SAT = LocalDate.of(2027,1,2);
    static EnrolledCourse entry(long id, String text) {
        Course c = new Course();
        c.setId(id);
        c.setTitle("Course " + id);
        EnrolledCourse e = new EnrolledCourse();
        e.setCourse(c);
        e.setAcademicStatus(AcademicStatus.CURRENT);
        e.setScheduleText(text);
        return e;
    }
    WeeklyScheduleService.Week week(EnrolledCourse... entries) {
        return WeeklyScheduleService.build(List.of(entries), SAT);
    }
    @Test void weekStartsSaturday() {
        var w = week();
        assertEquals(7,w.days().size());
        assertTrue(w.days().get(0).today());
        assertEquals(1,w.days().stream().filter(d -> d.today()).count());
        assertEquals("جمعه",w.days().get(6).day());
    }
    @Test void splitAndNormalize() {
        var e = entry(1,"سه شنبه ۸:۰۰ تا ۱۰:۰۰ B8 ** یکشنبه 08:00 - 10:00 **");
        e.setDeliveryMode("مجازی");
        var w = week(e);
        assertEquals(2,w.sessionCount());
        var s = w.days().get(3).sessions().get(0);
        assertEquals("08:00",s.start());
        assertEquals("B8",s.location());
        assertEquals("مجازی",s.course().deliveryMode());
        assertEquals("",w.days().get(1).sessions().get(0).location());
    }
    @Test void sortedOverlapsAndAdjacent() {
        var list = week(entry(3,"شنبه 10:00-11:00"),entry(1,"شنبه 08:00-10:00"),
                entry(2,"شنبه 09:00-09:30")).days().get(0).sessions();
        assertEquals(List.of(true,true,false),list.stream().map(s->s.conflict()).toList());
        assertEquals(1L,list.get(0).course().courseId());
    }
    @Test void missingAndPartial() {
        var w = week(entry(1,null),entry(2,"جمعه 10:00-12:00 ** جمعه 13:00-12:00"));
        assertEquals(1,w.sessionCount());
        assertEquals(2,w.unscheduled().size());
        assertEquals("UNPARSED",w.unscheduled().get(1).reason());
    }
    @Test void repeatedAndOld() {
        var old = entry(2,null);
        old.setAcademicStatus(AcademicStatus.PASSED);
        var w = week(old,entry(1,"شنبه 08:00-10:00 ** شنبه 08:00-10:00"));
        assertEquals(1,w.courseCount());
        assertEquals(1,w.sessionCount());
        assertTrue(w.unscheduled().isEmpty());
    }
    @Test void scopedToPrincipal() {
        var repo = mock(EnrolledCourseRepository.class);
        var service = new WeeklyScheduleService(repo);
        assertEquals(401,assertThrows(ResponseStatusException.class,()->service.forUser(null)).getStatusCode().value());
        var user = new User();
        user.setId(8L);
        service.forUser(user);
        verify(repo).findByStudentUserIdAndAcademicStatusIn(8L,List.of(AcademicStatus.CURRENT));
        verifyNoMoreInteractions(repo);
    }
}
