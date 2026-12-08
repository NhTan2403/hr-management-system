package vn.stu.mvp.security;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.department.Department;
import vn.stu.mvp.department.DepartmentRepository;
import vn.stu.mvp.department.DepartmentService;
import vn.stu.mvp.role.Role;
import vn.stu.mvp.role.RoleRepository;
import vn.stu.mvp.user.User;

/**
 * Phạm vi dữ liệu nhân sự của người gọi.
 * - Toàn bộ: SUPER_ADMIN, hoặc vai trò có quyền tạo hồ sơ (POST /api/users) — tức Phòng nhân sự.
 * - Theo phòng: người khác (Trưởng phòng) chỉ thấy nhân viên thuộc các phòng mình làm trưởng phòng, kể cả phòng con,
 *   và nhân viên nhận mình là quản lý trực tiếp.
 */
@Service
public class DataScope {

    private final RoleRepository roles;
    private final DepartmentRepository departments;
    private final DepartmentService departmentService;

    public DataScope(RoleRepository roles, DepartmentRepository departments, DepartmentService departmentService) {
        this.roles = roles;
        this.departments = departments;
        this.departmentService = departmentService;
    }

    @Transactional(readOnly = true)
    public boolean isFullScope(Long userId) {
        List<Role> list = roles.findByUserIdWithPermissions(userId);
        return list.stream().anyMatch(r -> Role.SUPER_ADMIN.equals(r.getName())
                || r.getPermissions().stream().anyMatch(p -> "POST".equals(p.getMethod()) && "/api/users".equals(p.getApiPath())));
    }

    @Transactional(readOnly = true)
    public boolean isSuperAdmin(Long userId) {
        return roles.findByUserIdWithPermissions(userId).stream().anyMatch(r -> Role.SUPER_ADMIN.equals(r.getName()));
    }

    /** Rỗng = được xem toàn bộ; ngược lại là tập id phòng ban được xem (có thể rỗng). */
    @Transactional(readOnly = true)
    public Optional<Set<Long>> departmentIds(Long userId) {
        if (isFullScope(userId)) return Optional.empty();
        Set<Long> managed = departments.findByManagerId(userId).stream().map(Department::getId).collect(Collectors.toSet());
        return Optional.of(departmentService.withDescendants(managed));
    }

    /** Người gọi có được xem / xử lý hồ sơ của nhân viên này không. */
    @Transactional(readOnly = true)
    public boolean canSee(Long callerId, User target) {
        if (target.getId().equals(callerId)) return true;
        Optional<Set<Long>> scope = departmentIds(callerId);
        if (scope.isEmpty()) return true;
        if (target.getManager() != null && target.getManager().getId().equals(callerId)) return true;
        return target.getDepartment() != null && scope.get().contains(target.getDepartment().getId());
    }
}
