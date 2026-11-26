package vn.stu.mvp.role;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import vn.stu.mvp.permission.PermissionResponse;

public record RoleResponse(Long id, String name, String description, List<PermissionResponse> permissions,
                           Instant createdAt, Instant updatedAt) {

    public static RoleResponse from(Role role) {
        List<PermissionResponse> permissions = role.getPermissions().stream()
                .map(PermissionResponse::from)
                .sorted(Comparator.comparing(PermissionResponse::id))
                .toList();
        return new RoleResponse(role.getId(), role.getName(), role.getDescription(), permissions,
                role.getCreatedAt(), role.getUpdatedAt());
    }
}
