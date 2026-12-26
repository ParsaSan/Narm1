package ir.pgu.dashboard.dto;

import ir.pgu.dashboard.model.RecentCourse;

import java.time.LocalDateTime;

public record RecentCourseResponse(
        Long id,
        Long courseId,
        String title,
        String instructor,
        LocalDateTime lastVisitedAt
) {
    public static RecentCourseResponse from(RecentCourse visit) {
        return new RecentCourseResponse(
                visit.getId(),
                visit.getCourseId(),
                visit.getTitle(),
                visit.getInstructor(),
                visit.getLastVisitedAt()
        );
    }
}
