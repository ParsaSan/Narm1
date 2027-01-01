package ir.pgu.course.controller;

import ir.pgu.course.dto.CourseDetailResponse;
import ir.pgu.course.model.Course;
import ir.pgu.course.model.CourseDetail;
import ir.pgu.course.repository.CourseDetailRepository;
import ir.pgu.course.repository.CourseRepository;
import ir.pgu.profile.repository.EnrolledCourseRepository;
import ir.pgu.user.model.User;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;

@RestController
@RequestMapping("/api/course-details")
public class CourseDetailController {

    private final CourseRepository courseRepository;
    private final CourseDetailRepository detailRepository;
    private final EnrolledCourseRepository enrolledRepository;

    public CourseDetailController(CourseRepository courseRepository,
                                  CourseDetailRepository detailRepository,
                                  EnrolledCourseRepository enrolledRepository) {
        this.courseRepository = courseRepository;
        this.detailRepository = detailRepository;
        this.enrolledRepository = enrolledRepository;
    }

    @GetMapping("/{id}")
    public CourseDetailResponse get(@PathVariable Long id,
                                @AuthenticationPrincipal User currentUser) {
    Course c = courseRepository.findById(id)
        .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND, "درس پیدا نشد"));
        CourseDetail d = detailRepository.findById(id).orElse(null);

        List<String> chapters = (d == null || d.getChapters() == null || d.getChapters().isBlank())
                ? List.of()
                : Arrays.stream(d.getChapters().split("\n"))
                        .map(String::trim)
                        .filter(s -> !s.isEmpty())
                        .toList();

        String courseDescription = c.getDescription() == null ? "" : c.getDescription();
        String about = (d == null || d.getAbout() == null || d.getAbout().isBlank())
                ? courseDescription
                : d.getAbout();

        var enrollment = currentUser == null || currentUser.getId() == null ? null :
                enrolledRepository.findByStudentUserIdAndCourseId(currentUser.getId(), id).orElse(null);
        var item = ir.pgu.course.dto.CourseResponse.forStudent(c, enrollment);
        return new CourseDetailResponse(item.getId(), item.getCode(), item.getTitle(),
                item.getInstructor(), item.getUnits() == null ? 0 : item.getUnits(),
                item.getScheduleText() == null ? "" : item.getScheduleText(), "",
                about, chapters, item.isEnrolled(), item.getAcademicStatus());
    }
}
