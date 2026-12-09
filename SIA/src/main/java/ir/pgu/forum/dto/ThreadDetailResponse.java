package ir.pgu.forum.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ThreadDetailResponse {
    private Long id;
    private Long courseId;
    private String courseTitle;
    private Long authorId;
    private String authorName;
    private String authorRole;
    private String title;
    private String content;
    private long postsCount;
    private boolean mine;
    private boolean canDelete;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private PagedResponse<PostResponse> posts;
}