package ir.pgu.forum.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateThreadRequest {

    @NotBlank(message = "عنوان موضوع تالار الزامی است.")
    @Size(max = 255, message = "عنوان حداکثر ۲۵۵ کاراکتر می‌تواند باشد.")
    private String title;

    @NotBlank(message = "متن موضوع الزامی است.")
    @Size(max = 4000, message = "متن موضوع حداکثر ۴۰۰۰ کاراکتر می‌تواند باشد.")
    private String content;
}