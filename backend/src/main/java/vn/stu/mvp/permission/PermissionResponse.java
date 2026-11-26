package vn.stu.mvp.permission;

import java.time.Instant;

public record PermissionResponse(Long id, String name, String apiPath, String method, String module,
                                 Instant createdAt, Instant updatedAt) {

    public static PermissionResponse from(Permission p) {
        return new PermissionResponse(p.getId(), p.getName(), p.getApiPath(), p.getMethod(), p.getModule(),
                p.getCreatedAt(), p.getUpdatedAt());
    }
}
