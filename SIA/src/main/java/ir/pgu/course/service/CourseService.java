
package ir.pgu.course.service;

import ir.pgu.course.dto.CourseAccessResult;
import ir.pgu.course.dto.CourseResponse;
import ir.pgu.course.model.Course;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.Set;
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

        Set<Long> enrolledCourseIds =
                enrolledCourseRepository.findByStudentUserId(
                                currentUser.getId()
                        ).stream()
                        .map(e -> e.getCourse().getId())
                        .collect(Collectors.toSet());

        return courses.stream()
                .map(course -> {

                    CourseAccessResult accessResult =
                            courseAccessService.checkAccess(
                                    currentUser, course
                            );

                    return new CourseResponse(
                            course.getId(),
                            course.getCode(),
                            course.getTitle(),
                            course.getEnglishTitle(),
                            course.getDescription(),
                            course.getUnits(),
                            course.getType(),
                            course.getInstructor(),
                            enrolledCourseIds.contains(course.getId()),
                            accessResult.accessible(),
                            accessResult.lockedReason()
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
