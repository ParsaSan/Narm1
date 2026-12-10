package ir.pgu.instructor.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReviewResponse {
    private Long id;
    private Long courseId;
    private String courseTitle;
    private Long instructorId;
    private String instructorName;
    private int rating;
    private String comment;
    private String displayName;
    private boolean useRealName;
    private String authorName;
    private boolean mine;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}