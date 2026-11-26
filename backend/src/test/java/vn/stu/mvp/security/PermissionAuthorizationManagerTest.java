package vn.stu.mvp.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import vn.stu.mvp.permission.Permission;
import vn.stu.mvp.role.Role;

class PermissionAuthorizationManagerTest {

    private final PermissionAuthorizationManager manager = new PermissionAuthorizationManager(null);

    private static Role role(String name, Permission... permissions) {
        Role role = new Role();
        role.setName(name);
        role.setPermissions(Set.of(permissions));
        return role;
    }

    @Test
    void matchesMethodAndPathPattern() {
        List<Role> roles = List.of(role("HR",
                new Permission("Xem", "/api/employees", "GET", "EMPLOYEE"),
                new Permission("Sửa", "/api/employees/{id}", "PUT", "EMPLOYEE")));

        assertTrue(manager.isAllowed(roles, "GET", "/api/employees"));
        assertTrue(manager.isAllowed(roles, "PUT", "/api/employees/15"));
        assertFalse(manager.isAllowed(roles, "DELETE", "/api/employees/15"), "sai phương thức");
        assertFalse(manager.isAllowed(roles, "GET", "/api/employees/15"), "chưa có quyền xem chi tiết");
        assertFalse(manager.isAllowed(roles, "PUT", "/api/employees/15/salary"), "{id} chỉ khớp một đoạn");
        assertFalse(manager.isAllowed(roles, "GET", "/api/users"));
    }

    @Test
    void superAdminBypassesAndNoRolesMeansDenied() {
        assertTrue(manager.isAllowed(List.of(role(Role.SUPER_ADMIN)), "DELETE", "/api/bat-ky/1"));
        assertFalse(manager.isAllowed(List.of(), "GET", "/api/employees"));
    }
}
