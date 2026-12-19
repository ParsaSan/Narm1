package ir.pgu.lms.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LmsProfileDto {
    private Long moodleUserId;
    private String firstName;
    private String lastName;
    private String email;
    private String studentNumber;
}