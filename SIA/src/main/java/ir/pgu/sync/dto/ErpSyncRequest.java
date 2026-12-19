package ir.pgu.sync.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ErpSyncRequest {
    @NotBlank(message = "رمز عبور دانشگاه الزامی است.")
    private String password;
}