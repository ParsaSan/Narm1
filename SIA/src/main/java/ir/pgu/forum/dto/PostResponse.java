package ir.pgu.forum.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PostResponse {
    private Long id;
    private Long threadId;
    private Long authorId;
    private String authorName;
    private String authorRole;
    private String content;
    private Long parentPostId;
    private String parentAuthorName;
    private String parentContentPreview;
    private boolean mine;
    private boolean canDelete;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}