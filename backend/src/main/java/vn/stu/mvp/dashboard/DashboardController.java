package vn.stu.mvp.dashboard;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.stu.mvp.company.CompanyRepository;
import vn.stu.mvp.department.DepartmentRepository;
import vn.stu.mvp.leave.LeaveRequest;
import vn.stu.mvp.leave.LeaveRequestRepository;
import vn.stu.mvp.permission.PermissionRepository;
import vn.stu.mvp.position.PositionRepository;
import vn.stu.mvp.role.RoleRepository;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.UserRepository;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    public record DepartmentStat(Long id, String name, long total) {
    }

    /** totalEmployees: nhân viên chưa nghỉ việc; totalUsers: mọi tài khoản. */
    public record DashboardResponse(long totalEmployees, long totalUsers, long totalCompanies, long totalDepartments,
                                    long totalPositions, long totalRoles, long totalPermissions, long pendingLeaves,
                                    List<DepartmentStat> employeesByDepartment) {
    }

    private final UserRepository users;
    private final CompanyRepository companies;
    private final DepartmentRepository departments;
    private final PositionRepository positions;
    private final RoleRepository roles;
    private final PermissionRepository permissions;
    private final LeaveRequestRepository leaves;

    public DashboardController(UserRepository users, CompanyRepository companies, DepartmentRepository departments,
                               PositionRepository positions, RoleRepository roles, PermissionRepository permissions,
                               LeaveRequestRepository leaves) {
        this.users = users;
        this.companies = companies;
        this.departments = departments;
        this.positions = positions;
        this.roles = roles;
        this.permissions = permissions;
        this.leaves = leaves;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public DashboardResponse summary() {
        Map<Long, Long> counts = users.countActiveByDepartment();
        List<DepartmentStat> byDepartment = departments.findAll().stream()
                .map(d -> new DepartmentStat(d.getId(), d.getName(), counts.getOrDefault(d.getId(), 0L)))
                .filter(s -> s.total() > 0)
                .sorted(Comparator.comparingLong(DepartmentStat::total).reversed().thenComparing(DepartmentStat::name))
                .toList();
        return new DashboardResponse(users.countByStatusNot(EmployeeStatus.RESIGNED), users.count(), companies.count(),
                departments.count(), positions.count(), roles.count(), permissions.count(),
                leaves.countByStatus(LeaveRequest.Status.PENDING), byDepartment);
    }
}
