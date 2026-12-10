package ir.pgu.instructor.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class CourseReviewsResponse {
    private Long courseId;
    private Long instructorId;
    private String instructorName;
    private double averageRating;
    private long totalReviews;
    private Map<Integer, Long> ratingDistribution;
    private String myNickname;
    private ReviewResponse myReview;
    private List<ReviewResponse> reviews;
}