package ir.pgu.dashboard.controller;

import ir.pgu.dashboard.dto.RecentCourseResponse;
import ir.pgu.dashboard.model.Banner;
import ir.pgu.dashboard.model.DashboardStats;
import ir.pgu.dashboard.model.RecentCourse;
import ir.pgu.dashboard.service.DashboardService;
import ir.pgu.user.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/stats")
    public DashboardStats getStats(
            @AuthenticationPrincipal User currentUser
    ) {
        return dashboardService.getBasicStats(currentUser);
    }

    @GetMapping("/banners")
    public List<Banner> getBanners() {
        return dashboardService.getAllBanners();
    }

    @GetMapping("/recent-courses")
    public List<RecentCourseResponse> getRecentCourses(
            @AuthenticationPrincipal User currentUser
    ) {
        return dashboardService.getRecentCourses(currentUser).stream()
                .map(RecentCourseResponse::from)
                .toList();
    }

    @PostMapping("/recent-courses/visit")
    public RecentCourseResponse visitCourse(
            @RequestBody RecentCourse course,
            @AuthenticationPrincipal User currentUser
    ) {
        RecentCourse visit = dashboardService.recordCourseVisit(
                currentUser,
                course.getCourseId(),
                course.getTitle(),
                course.getInstructor()
        );
        return RecentCourseResponse.from(visit);
    }
}
