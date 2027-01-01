package ir.pgu.instructor;

import ir.pgu.course.model.Course;
import ir.pgu.instructor.controller.CourseTeachersController;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.instructor.model.*;
import ir.pgu.instructor.repository.*;
import ir.pgu.profile.model.*;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.user.model.User;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MultiInstructorTest {
    final CourseRepository courses = mock(CourseRepository.class);
    final InstructorRepository teachers = mock(InstructorRepository.class);
    final EnrolledCourseRepository entries = mock(EnrolledCourseRepository.class);
    final CourseTeachersController service = new CourseTeachersController(courses, teachers, entries);
    final Course course = new Course();
    final User user = new User();
    final Instructor a = new Instructor(), b = new Instructor();
    final EnrolledCourse entry = new EnrolledCourse();

    MultiInstructorTest() {
        course.setId(1L);
        user.setId(9L);
        a.setId(2L); a.setName("یک");
        b.setId(3L); b.setName("دو");
        entry.setInstructorName("یک");
        entry.setAcademicStatus(AcademicStatus.PASSED);
        when(courses.findById(1L)).thenReturn(Optional.of(course));
        when(entries.findByStudentUserIdAndCourseId(9L,1L)).thenReturn(Optional.of(entry));
        when(entries.instructorNamesForCourse(1L)).thenReturn(List.of("دو","يك","یک"));
        when(teachers.findAll()).thenReturn(List.of(a,b));
    }
    @Test void personalFirst() {
        var list = service.teachers(1L,user);
        assertEquals(2,list.size());
        assertTrue(list.get(0).myInstructor());
        assertFalse(list.get(1).myInstructor());
        entry.setInstructorName("دو");
        assertEquals(3L,service.teachers(1L,user).get(0).instructorId());
    }
}
