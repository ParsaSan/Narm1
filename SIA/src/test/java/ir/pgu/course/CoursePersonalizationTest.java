package ir.pgu.course;

import ir.pgu.course.dto.CourseResponse;
import ir.pgu.course.model.Course;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.course.service.CourseService;
import ir.pgu.profile.model.*;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.user.model.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CoursePersonalizationTest {
    final CourseRepository courses = mock(CourseRepository.class);
    final EnrolledCourseRepository entries = mock(EnrolledCourseRepository.class);
    final CourseService service = new CourseService(courses, entries);
    final Course course = new Course();
    final User student = new User();

    CoursePersonalizationTest() {
        student.setId(5L);
        student.setRole(Role.STUDENT);
        course.setId(7L);
        course.setCode("C123");
        course.setInstructor("default");
        course.setTitle("Example");
        when(courses.findAll()).thenReturn(List.of(course));
        when(courses.findById(7L)).thenReturn(Optional.of(course));
    }

    @Test void noEnrollmentHidesPersonalFieldsAndSearch() {
        var item = service.getCourseById(7L, student).orElseThrow();
        assertTrue(item.isAccessible());
        assertNull(item.getCode());
        assertNull(item.getInstructor());
        assertEquals("NOT_TAKEN",item.getAcademicStatus());
        assertTrue(service.getCoursesForUser(null,"C123",student).isEmpty());
        assertEquals(1, service.getCoursesForUser(null,"Example",student).size());
    }

    @Test void personalFieldsAreScopedToTheStudent() {
        var entry = new EnrolledCourse();
        entry.setInstructorName("own");
        entry.setCourse(course);
        when(entries.findByStudentUserId(5L)).thenReturn(List.of(entry));
        for (var status : List.of(AcademicStatus.PASSED,AcademicStatus.CURRENT,AcademicStatus.FAILED)) {
            entry.setAcademicStatus(status);
            var view = service.getCoursesForUser(null,null,student).get(0);
            assertEquals("own",view.getInstructor());
            assertEquals("C123",view.getCode());
            assertEquals(status.name(),view.getAcademicStatus());
        }
        var other = new User();
        other.setId(6L);
        assertNull(service.getCoursesForUser(null,null,other).get(0).getCode());
    }

    @Test void unknownStatusIsPreserved() {
        var entry = new EnrolledCourse();
        entry.setAcademicStatus(AcademicStatus.UNKNOWN);
        var item = CourseResponse.forStudent(course,entry);
        assertTrue(item.isAccessible());
        assertEquals("UNKNOWN",item.getAcademicStatus());
    }
}
