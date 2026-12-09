package ir.pgu.forum.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreatePostRequest {

    @NotBlank(message = "متن پیام الزامی است.")
    @Size(max = 4000, message = "متن پیام حداکثر ۴۰۰۰ کاراکتر می‌تواند باشد.")
    private String content;

    private Long parentPostId;
}