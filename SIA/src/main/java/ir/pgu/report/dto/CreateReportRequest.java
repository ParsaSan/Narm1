package ir.pgu.report.dto;

import ir.pgu.report.model.ReportTargetType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateReportRequest {

    @NotNull(message = "نوع محتوای گزارش‌شده الزامی است.")
    private ReportTargetType targetType;

    @NotNull(message = "شناسه محتوا الزامی است.")
    private Long targetId;

    @NotBlank(message = "دلیل گزارش الزامی است.")
    @Size(max = 500, message = "دلیل گزارش حداکثر ۵۰۰ کاراکتر می‌تواند باشد.")
    private String reason;
}