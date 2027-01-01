package ir.pgu.course;

import com.fasterxml.jackson.databind.ObjectMapper;
import ir.pgu.course.dto.CourseResponse;
import ir.pgu.course.model.Course;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.course.service.CourseService;
import ir.pgu.enrollment.EligibleCourseService;
import ir.pgu.profile.model.*;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.resource.model.*;
import ir.pgu.resource.repository.ResourceRepository;
import ir.pgu.resource.service.*;
import ir.pgu.user.model.*;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CoursePersonalizationTest {
    final CourseRepository courses = mock(CourseRepository.class);
    final EnrolledCourseRepository entries = mock(EnrolledCourseRepository.class);
    final CourseService service = new CourseService(courses, entries);
    final Course course = new Course();
    final User student = new User();
    final ResourceRepository resources = mock(ResourceRepository.class);
    final FileStorageService storage = mock(FileStorageService.class);
    final ResourceService files = new ResourceService(resources, courses, storage, new EligibleCourseService(entries));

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
        var json = new ObjectMapper().valueToTree(item);
        assertFalse(json.required("canContribute").asBoolean());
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
            assertTrue(view.isCanContribute());
            assertEquals("own",view.getInstructor());
            assertEquals("C123",view.getCode());
            assertEquals(status.name(),view.getAcademicStatus());
        }
        var other = new User();
        other.setId(6L);
        assertNull(service.getCoursesForUser(null,null,other).get(0).getCode());
    }

    @Test void unknownIsReadOnly() {
        var entry = new EnrolledCourse();
        entry.setAcademicStatus(AcademicStatus.UNKNOWN);
        var item = CourseResponse.forStudent(course,entry);
        assertTrue(item.isAccessible());
        assertFalse(item.isCanContribute());
        assertEquals("UNKNOWN",item.getAcademicStatus());
    }

    @Test void uploadDeniedBeforeFileStorage() {
        var file = new MockMultipartFile("file","a.pdf","application/pdf",new byte[]{1});
        var error = assertThrows(ResponseStatusException.class,
                () -> files.uploadResource(file,"example","",7L,true,student));
        assertEquals(403,error.getStatusCode().value());
        verifyNoInteractions(storage);
    }

    @Test void otherStudentsCanOnlyDownloadPublicFiles() {
        var owner = new User();
        owner.setId(1L);
        var file = mock(Resource.class);
        when(file.getUploader()).thenReturn(owner);
        when(file.getVisibility()).thenReturn(Visibility.PRIVATE,Visibility.PUBLIC);
        when(resources.findWithDetailsById(9L)).thenReturn(Optional.of(file));
        assertEquals(403,assertThrows(ResponseStatusException.class,
                () -> files.downloadResource(9L,student)).getStatusCode().value());
        verifyNoInteractions(storage);
        assertNotNull(files.downloadResource(9L,student));
    }
}
