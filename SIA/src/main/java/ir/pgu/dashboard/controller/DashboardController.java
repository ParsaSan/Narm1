package ir.pgu.dashboard.controller;

import ir.pgu.dashboard.model.Banner;
import ir.pgu.dashboard.model.DashboardStats;
import ir.pgu.dashboard.model.RecentCourse;
import ir.pgu.dashboard.service.DashboardService;
import lombok.RequiredArgsConstructor;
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

    // Û±. Ø¯Ø±ÛŒØ§ÙØª Ø¢Ù…Ø§Ø± Ø§ÙˆÙ„ÛŒÙ‡ Ø³Ø§Ù…Ø§Ù†Ù‡
    @GetMapping("/stats")
    public DashboardStats getStats() {
        return dashboardService.getBasicStats();
    }

    // Û². Ø¯Ø±ÛŒØ§ÙØª Ø¨Ù†Ø±Ù‡Ø§ÛŒ ØµÙØ­Ù‡ Ø®Ø§Ù†Ù‡
    @GetMapping("/banners")
    public List<Banner> getBanners() {
        return dashboardService.getAllBanners();
    }

    // Û³. Ø¯Ø±ÛŒØ§ÙØª Û³ Ø¯Ø±Ø³ Ø§Ø®ÛŒØ±Ø§Ù‹ Ø¨Ø§Ø²Ø¯ÛŒØ¯Ø´Ø¯Ù‡ Ú©Ø§Ø±Ø¨Ø±
    @GetMapping("/recent-courses")
    public List<RecentCourse> getRecentCourses() {
        return dashboardService.getRecentCourses();
    }

    // Û´. Ø«Ø¨Øª ÛŒØ§ Ø¨Ù‡â€ŒØ±ÙˆØ²Ø±Ø³Ø§Ù†ÛŒ Ø¨Ø§Ø²Ø¯ÛŒØ¯ ÛŒÚ© Ø¯Ø±Ø³
    @PostMapping("/recent-courses/visit")
    public RecentCourse visitCourse(@RequestBody RecentCourse course) {
        return dashboardService.recordCourseVisit(course.getId(), course.getTitle(), course.getInstructor());
    }
}
