package ir.pgu.report.dto;

import ir.pgu.report.model.ReportStatus;
import ir.pgu.report.model.ReportTargetType;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReportResponse {
    private Long id;
    private ReportTargetType targetType;
    private Long targetId;
    private String targetPreview;
    private String targetAuthorName;
    private boolean targetExists;
    private Long reporterId;
    private String reporterName;
    private String reason;
    private ReportStatus status;
    private String resolvedByName;
    private String resolutionNote;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;
}