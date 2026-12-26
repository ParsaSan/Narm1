package ir.pgu.lms.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LmsEventDto {
    private Long externalId;
    private boolean completionConfirmed;
    private String title;
    private String description;
    private LocalDateTime dueDate;
    private Long courseId;
    private String courseName;
    private String courseShortName;
}