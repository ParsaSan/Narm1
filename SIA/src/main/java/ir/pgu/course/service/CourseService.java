
package ir.pgu.course.service;

import ir.pgu.course.dto.CourseAccessResult;
import ir.pgu.course.dto.CourseResponse;
import ir.pgu.course.model.Course;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.profile.model.EnrolledCourse;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CourseService {

    private final CourseRepository courseRepository;
    private final EnrolledCourseRepository enrolledCourseRepository;
    private final CourseAccessService courseAccessService;

    public List<Course> getCourses(String type, String search) {
        if (search != null && !search.trim().isEmpty()) {
            return courseRepository.findByTitleContainingIgnoreCaseOrEnglishTitleContainingIgnoreCaseOrCodeContainingIgnoreCaseOrInstructorContainingIgnoreCase(
                    search, search, search, search
            );
        }

        if (type != null && !type.equals("همه") && !type.trim().isEmpty()) {
            return courseRepository.findByType(type);
        }

        return courseRepository.findAll();
    }

    public List<CourseResponse> getCoursesForUser(
            String type, String search, User currentUser) {

        List<Course> courses = getCourses(type, search);

        Map<Long, EnrolledCourse> enrolledByCourseId =
                enrolledCourseRepository.findByStudentUserId(
                                currentUser.getId()
                        ).stream()
                        .collect(Collectors.toMap(
                                e -> e.getCourse().getId(),
                                e -> e,
                                (first, second) -> first));

        return courses.stream()
                .map(course -> {

                    CourseAccessResult accessResult =
                            courseAccessService.checkAccess(
                                    currentUser, course
                            );

                    EnrolledCourse enrollment =
                            enrolledByCourseId.get(course.getId());

                    String instructor = (enrollment != null
                            && enrollment.getInstructorName() != null
                            && !enrollment.getInstructorName().isBlank())
                            ? enrollment.getInstructorName()
                            : course.getInstructor();

                    return new CourseResponse(
                            course.getId(),
                            course.getCode(),
                            course.getTitle(),
                            course.getEnglishTitle(),
                            course.getDescription(),
                            course.getUnits(),
                            course.getType(),
                            instructor,
                            enrollment != null,
                            accessResult.accessible(),
                            accessResult.lockedReason(),
                            enrollment == null || enrollment.getAcademicStatus() == null
                                    ? null
                                    : enrollment.getAcademicStatus().name(),
                            enrollment == null ? null : enrollment.getTerm(),
                            enrollment == null ? null : enrollment.getGroupNo(),
                            enrollment == null ? null : enrollment.getDeliveryMode(),
                            enrollment == null ? null : enrollment.getScheduleText()
                    );
                })
                .toList();
    }

    public Optional<Course> getCourseById(Long id) {
        return courseRepository.findById(id);
    }

    public Course saveCourse(Course course) {
        return courseRepository.save(course);
    }
}
