
package ir.pgu.admin.dto;

import ir.pgu.user.model.Role;

import java.time.LocalDateTime;

public record AdminUserResponse(
        Long id,
        String firstName,
        String lastName,
        String nickname,
        String studentNumber,
        String phoneNumber,
        Role role,
        LocalDateTime createdAt
) {
}
