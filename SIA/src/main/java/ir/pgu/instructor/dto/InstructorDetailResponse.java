package ir.pgu.instructor.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class InstructorDetailResponse {
    private Long id;
    private String name;
    private String department;
    private String bio;
    private double averageRating;
    private long totalReviews;
    private Map<Integer, Long> ratingDistribution;
    private List<InstructorCourseDto> courses;
    private List<ReviewResponse> reviews;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InstructorCourseDto {
        private Long id;
        private String code;
        private String title;
    }
}