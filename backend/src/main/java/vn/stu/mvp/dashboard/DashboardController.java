package vn.stu.mvp.dashboard;

import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.stu.mvp.company.CompanyRepository;
import vn.stu.mvp.employee.EmployeeRepository;
import vn.stu.mvp.leave.LeaveRequest;
import vn.stu.mvp.leave.LeaveRequestRepository;
import vn.stu.mvp.permission.PermissionRepository;
import vn.stu.mvp.role.RoleRepository;
import vn.stu.mvp.user.UserRepository;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    public record DepartmentStat(String name, long total) {
    }

    public record DashboardResponse(long totalEmployees, long totalUsers, long totalCompanies, long totalRoles,
                                    long totalPermissions, long pendingLeaves,
                                    List<DepartmentStat> employeesByDepartment) {
    }

    private final EmployeeRepository employees;
    private final UserRepository users;
    private final CompanyRepository companies;
    private final RoleRepository roles;
    private final PermissionRepository permissions;
    private final LeaveRequestRepository leaves;

    public DashboardController(EmployeeRepository employees, UserRepository users, CompanyRepository companies,
                               RoleRepository roles, PermissionRepository permissions, LeaveRequestRepository leaves) {
        this.leaves = leaves;
        this.employees = employees;
        this.users = users;
        this.companies = companies;
        this.roles = roles;
        this.permissions = permissions;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public DashboardResponse summary() {
        List<DepartmentStat> byDepartment = employees.countByDepartment().stream()
                .map(d -> new DepartmentStat(d.getName(), d.getTotal()))
                .toList();
        return new DashboardResponse(employees.count(), users.count(), companies.count(), roles.count(),
                permissions.count(), leaves.countByStatus(LeaveRequest.Status.PENDING), byDepartment);
    }
}
