
package ir.pgu.admin.dto;

import ir.pgu.user.model.Role;

public record UpdateUserRoleRequest(
        Role role
) {
}
