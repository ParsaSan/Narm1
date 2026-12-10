package ir.pgu.report.dto;

import ir.pgu.report.model.ReportAction;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResolveReportRequest {

    @NotNull(message = "نوع اقدام (DELETE_CONTENT یا REJECT) الزامی است.")
    private ReportAction action;

    @Size(max = 500, message = "توضیح بررسی حداکثر ۵۰۰ کاراکتر می‌تواند باشد.")
    private String note;
}