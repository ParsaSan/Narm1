package ir.pgu.instructor.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReviewRequest {

    @NotNull(message = "امتیاز الزامی است.")
    @Min(value = 1, message = "امتیاز باید بین ۱ تا ۵ باشد.")
    @Max(value = 5, message = "امتیاز باید بین ۱ تا ۵ باشد.")
    private Integer rating;

    @Size(max = 1000, message = "متن نظر حداکثر ۱۰۰۰ کاراکتر می‌تواند باشد.")
    private String comment;

    private Boolean useRealName = false;

    @Size(max = 50, message = "نام مستعار حداکثر ۵۰ کاراکتر می‌تواند باشد.")
    private String nickname;
}