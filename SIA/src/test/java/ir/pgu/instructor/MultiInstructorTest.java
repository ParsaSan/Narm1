package ir.pgu.instructor;

import ir.pgu.course.model.Course;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.enrollment.EligibleCourseService;
import ir.pgu.instructor.dto.ReviewRequest;
import ir.pgu.instructor.model.*;
import ir.pgu.instructor.repository.*;
import ir.pgu.instructor.service.InstructorReviewService;
import ir.pgu.profile.model.*;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.report.service.ContentFilterService;
import ir.pgu.user.model.User;
import ir.pgu.user.repository.UserRepository;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MultiInstructorTest {
    final InstructorReviewRepository reviews = mock(InstructorReviewRepository.class);
    final CourseRepository courses = mock(CourseRepository.class);
    final InstructorRepository teachers = mock(InstructorRepository.class);
    final EnrolledCourseRepository entries = mock(EnrolledCourseRepository.class);
    final InstructorReviewService service = new InstructorReviewService(reviews, teachers, courses,
            entries, mock(UserRepository.class), new ContentFilterService());
    final Course course = new Course();
    final User user = new User();
    final Instructor a = new Instructor(), b = new Instructor();
    final EnrolledCourse entry = new EnrolledCourse();
    final ReviewRequest body = new ReviewRequest();

    MultiInstructorTest() {
        course.setId(1L);
        user.setId(9L);
        a.setId(2L); a.setName("یک");
        b.setId(3L); b.setName("دو");
        entry.setInstructorName("یک");
        entry.setAcademicStatus(AcademicStatus.PASSED);
        body.setRating(4);
        when(courses.findById(1L)).thenReturn(Optional.of(course));
        when(entries.findByStudentUserIdAndCourseId(9L,1L)).thenReturn(Optional.of(entry));
        when(entries.existsByStudentUserIdAndCourseIdAndAcademicStatusIn(9L,1L,EligibleCourseService.ELIGIBLE)).thenReturn(true);
        when(entries.instructorNamesForCourse(1L)).thenReturn(List.of("دو","يك","یک"));
        when(teachers.findAll()).thenReturn(List.of(a,b));
        when(reviews.save(any())).thenAnswer(i -> i.getArgument(0));
    }
    InstructorReview row(Instructor teacher,int score) {
        var r = new InstructorReview();
        r.setId(teacher.getId()); r.setCourse(course); r.setUser(user);
        r.setInstructor(teacher); r.setRating(score); return r;
    }
    void error(int status, Runnable call) {
        assertEquals(status,assertThrows(ResponseStatusException.class,call::run).getStatusCode().value());
    }
    @Test void personalFirstAndSeparateScores() {
        when(reviews.findByCourseIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(row(a,5),row(b,2)));
        var list = service.teachers(1L,user);
        assertEquals(2,list.size());
        assertTrue(list.get(0).myInstructor());
        assertFalse(list.get(1).myInstructor());
        assertEquals(5.0,list.get(0).averageRating());
        assertEquals(2.0,list.get(1).averageRating());
        assertEquals(1,service.getCourseReviews(1L,user,3L).getTotalReviews());
        assertEquals(2L,service.getCourseReviews(1L,user,null).getInstructorId());
    }
    @Test void secondStudentHasDifferentTeacher() {
        entry.setInstructorName("دو");
        assertEquals(3L,service.teachers(1L,user).get(0).instructorId());
    }
    @Test void canRateBoth() {
        for (Long id : List.of(2L,3L)) assertEquals(id,service.createReview(1L,body,user,id).getInstructorId());
    }
    @Test void onlyLinkedTeachers() {
        error(404,()->service.createReview(1L,body,user,4L));
        verify(reviews,never()).save(any());
    }
    @Test void readOnlyWithoutEnrollment() {
        var other = new User(); other.setId(12L);
        assertEquals(2,service.teachers(1L,other).size());
        assertTrue(service.teachers(1L,other).stream().noneMatch(t -> t.myInstructor() || t.canContribute()));
        assertEquals(3L,service.getCourseReviews(1L,other,3L).getInstructorId());
        error(403,()->service.createReview(1L,body,other,3L));
        assertNotNull(service.getCourseReviews(1L,other,null).getInstructorId());
    }
    @Test void existingRatingDoesNotBlockOtherTeacher() {
        when(reviews.existsByUserIdAndInstructorIdAndCourseId(9L,2L,1L)).thenReturn(true);
        error(409,()->service.createReview(1L,body,user,2L));
        assertEquals(3L,service.createReview(1L,body,user,3L).getInstructorId());
    }
    @Test void editAndDeleteScopedToOwnerAndTeacher() {
        var r = row(b,2);
        when(reviews.findByUserIdAndInstructorIdAndCourseId(9L,3L,1L)).thenReturn(Optional.of(r));
        assertEquals(4,service.updateOwnReview(1L,body,user,3L).getRating());
        error(404,()->service.deleteOwnReview(1L,user,2L));
        service.deleteOwnReview(1L,user,3L);
        verify(reviews).delete(r);
    }
    @Test void filterStillApplied() {
        body.setComment("idiot");
        error(400,()->service.createReview(1L,body,user,3L));
    }
}
