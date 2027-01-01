
package ir.pgu.course.service;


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

    private boolean matches(CourseResponse item, String query) {
        if (query == null || query.isBlank()) return true;
        String key = query.strip().toLowerCase(java.util.Locale.ROOT);
        return java.util.stream.Stream.of(item.getTitle(), item.getEnglishTitle(),
                item.getCode(), item.getInstructor())
                .anyMatch(v -> v != null && v.toLowerCase(java.util.Locale.ROOT).contains(key));
    }

    public List<CourseResponse> getCoursesForUser(
            String type, String search, User currentUser) {

        List<Course> courses = type == null || type.isBlank() || "همه".equals(type)
                ? courseRepository.findAll() : courseRepository.findByType(type);

        Map<Long, EnrolledCourse> enrolledByCourseId =
                enrolledCourseRepository.findByStudentUserId(
                                currentUser.getId()
                        ).stream()
                        .collect(Collectors.toMap(
                                e -> e.getCourse().getId(),
                                e -> e,
                                (first, second) -> first));

        return courses.stream()
                .map(c -> CourseResponse.forStudent(c, enrolledByCourseId.get(c.getId())))
                .filter(item -> matches(item, search))
                .toList();
    }

    public Optional<CourseResponse> getCourseById(Long id, User user) {
        return courseRepository.findById(id).map(c -> CourseResponse.forStudent(c,
                enrolledCourseRepository.findByStudentUserIdAndCourseId(user.getId(), id).orElse(null)));
    }

    public Course saveCourse(Course course) {
        return courseRepository.save(course);
    }
}
