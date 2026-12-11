
package ir.pgu.enrollment;

import ir.pgu.course.dto.CourseResponse;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/courses/eligible-for-upload")
@RequiredArgsConstructor
public class EligibleCourseController {

    private final EligibleCourseService service;

    @GetMapping
    public List<CourseResponse> get(
            @AuthenticationPrincipal User currentUser
    ) {
        return service.getEligibleCourses(currentUser.getId());
    }
}
