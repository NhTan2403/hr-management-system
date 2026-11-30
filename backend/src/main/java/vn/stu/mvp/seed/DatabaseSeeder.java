package vn.stu.mvp.seed;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.company.Company;
import vn.stu.mvp.company.CompanyRepository;
import vn.stu.mvp.employee.Employee;
import vn.stu.mvp.employee.EmployeeRepository;
import vn.stu.mvp.permission.Permission;
import vn.stu.mvp.permission.PermissionRepository;
import vn.stu.mvp.role.Role;
import vn.stu.mvp.role.RoleRepository;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Chạy mỗi lần khởi động, chỉ thêm thứ còn thiếu nên chạy lại nhiều lần vẫn an toàn:
 * danh mục quyền, 3 vai trò mặc định và một tài khoản quản trị đầu tiên.
 */
@Component
public class DatabaseSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSeeder.class);

    private final PermissionRepository permissions;
    private final RoleRepository roles;
    private final UserRepository users;
    private final CompanyRepository companies;
    private final EmployeeRepository employees;
    private final PasswordEncoder passwordEncoder;
    private final String adminEmail;
    private final String adminPassword;
    private final boolean sampleData;

    public DatabaseSeeder(PermissionRepository permissions, RoleRepository roles, UserRepository users,
                          CompanyRepository companies, EmployeeRepository employees,
                          PasswordEncoder passwordEncoder,
                          @Value("${app.seed.admin-email}") String adminEmail,
                          @Value("${app.seed.admin-password:}") String adminPassword,
                          @Value("${app.seed.sample-data:false}") boolean sampleData) {
        this.permissions = permissions;
        this.roles = roles;
        this.users = users;
        this.companies = companies;
        this.employees = employees;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.sampleData = sampleData;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Permission> all = seedPermissions();
        seedRole(Role.SUPER_ADMIN, "Toàn quyền hệ thống", all);
        seedRole("HR", "Nhân sự: quản lý nhân viên, duyệt nghỉ phép, xem công ty và người dùng", all.stream()
                .filter(p -> Set.of("EMPLOYEE", "DASHBOARD", "LEAVE").contains(p.getModule())
                        || (p.getMethod().equals("GET") && Set.of("COMPANY", "USER").contains(p.getModule())))
                .toList());
        // Nhân viên chỉ cần xem danh bạ; nghỉ phép và hồ sơ của mình dùng API /api/me/**, /api/auth/** (chỉ cần đăng nhập)
        seedRole(Role.USER, "Nhân viên: xem danh bạ", all.stream()
                .filter(p -> p.getMethod().equals("GET") && p.getApiPath().equals("/api/employees"))
                .toList());
        grantNewLeavePermissionsToHr(all);
        seedAdmin();
        if (sampleData) seedSampleData();
    }

    private List<Permission> seedPermissions() {
        List<Permission> wanted = new ArrayList<>();
        addCrud(wanted, "EMPLOYEE", "/api/employees", "nhân viên");
        addCrud(wanted, "USER", "/api/users", "người dùng");
        addCrud(wanted, "COMPANY", "/api/companies", "công ty");
        addCrud(wanted, "ROLE", "/api/roles", "vai trò");
        addCrud(wanted, "PERMISSION", "/api/permissions", "quyền");
        wanted.add(new Permission("Xem tổng quan", "/api/dashboard", "GET", "DASHBOARD"));
        wanted.add(new Permission("Xem danh sách đơn nghỉ phép", "/api/leaves", "GET", "LEAVE"));
        wanted.add(new Permission("Xem chi tiết đơn nghỉ phép", "/api/leaves/{id}", "GET", "LEAVE"));
        wanted.add(new Permission("Duyệt / từ chối đơn nghỉ phép", "/api/leaves/{id}/*", "PUT", "LEAVE"));
        for (Permission p : wanted) {
            if (!permissions.existsByApiPathAndMethod(p.getApiPath(), p.getMethod())) {
                permissions.save(p);
            }
        }
        return permissions.findAll();
    }

    private static void addCrud(List<Permission> list, String module, String path, String label) {
        list.add(new Permission("Xem danh sách " + label, path, "GET", module));
        list.add(new Permission("Xem chi tiết " + label, path + "/{id}", "GET", module));
        list.add(new Permission("Thêm " + label, path, "POST", module));
        list.add(new Permission("Sửa " + label, path + "/{id}", "PUT", module));
        list.add(new Permission("Xóa " + label, path + "/{id}", "DELETE", module));
    }

    /** Chỉ tạo khi chưa có; vai trò đã tồn tại thì giữ nguyên quyền mà quản trị viên đã chỉnh. */
    private void seedRole(String name, String description, List<Permission> granted) {
        if (roles.existsByName(name)) return;
        Role role = new Role();
        role.setName(name);
        role.setDescription(description);
        role.setPermissions(new LinkedHashSet<>(granted));
        roles.save(role);
    }

    /**
     * Cơ sở dữ liệu tạo từ bản 2.0.0 đã có vai trò HR nhưng chưa có module nghỉ phép.
     * Chỉ cấp một lần: khi HR chưa có quyền LEAVE nào (quản trị viên tự gỡ sau thì không cấp lại
     * trừ khi gỡ hết).
     */
    private void grantNewLeavePermissionsToHr(List<Permission> all) {
        roles.findByName("HR").ifPresent(hr -> {
            boolean hasLeave = hr.getPermissions().stream().anyMatch(p -> p.getModule().equals("LEAVE"));
            if (hasLeave) return;
            all.stream().filter(p -> p.getModule().equals("LEAVE")).forEach(hr.getPermissions()::add);
            roles.save(hr);
        });
    }

    private void seedAdmin() {
        if (users.count() > 0) return;
        String password = adminPassword;
        boolean generated = password == null || password.isBlank();
        if (generated) password = randomPassword();
        User admin = new User();
        admin.setName("Quản trị viên");
        admin.setEmail(adminEmail.trim().toLowerCase());
        admin.setPassword(passwordEncoder.encode(password));
        roles.findByName(Role.SUPER_ADMIN).ifPresent(role -> admin.getRoles().add(role));
        users.save(admin);
        if (generated) {
            // Chỉ in một lần duy nhất, lúc tạo tài khoản đầu tiên. Hãy đổi mật khẩu sau khi đăng nhập.
            log.warn("Đã tạo tài khoản quản trị {} với mật khẩu tạm: {}", admin.getEmail(), password);
        } else {
            log.info("Đã tạo tài khoản quản trị {} với mật khẩu lấy từ ADMIN_PASSWORD", admin.getEmail());
        }
    }

    private static String randomPassword() {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 16; i++) sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
        return sb.toString();
    }

    /** Dữ liệu mẫu để thử giao diện, bật bằng SEED_SAMPLE_DATA=true. Chỉ thêm vào bảng đang trống. */
    private void seedSampleData() {
        if (companies.count() == 0) {
            companies.save(company("Công ty TNHH Sao Mai", "Phần mềm quản trị doanh nghiệp", "Quận 8, TP. Hồ Chí Minh"));
            companies.save(company("Công ty CP Bình Minh", "Dịch vụ tuyển dụng và đào tạo", "Cầu Giấy, Hà Nội"));
            companies.save(company("Công ty TNHH Hải Âu", "Thương mại điện tử", "Hải Châu, Đà Nẵng"));
        }
        if (employees.count() == 0) {
            String[][] rows = {
                    {"NV0001", "Nguyễn Văn An", "an.nguyen@example.com", "Phòng Kỹ thuật", "Lập trình viên"},
                    {"NV0002", "Trần Thị Bích", "bich.tran@example.com", "Phòng Nhân sự", "Chuyên viên tuyển dụng"},
                    {"NV0003", "Lê Hoàng Cường", "cuong.le@example.com", "Phòng Kỹ thuật", "Kiểm thử viên"},
                    {"NV0004", "Phạm Thu Dung", "dung.pham@example.com", "Phòng Kế toán", "Kế toán viên"},
                    {"NV0005", "Võ Minh Đức", "duc.vo@example.com", "Phòng Kinh doanh", "Nhân viên kinh doanh"},
                    {"NV0006", "Đặng Ngọc Hà", "ha.dang@example.com", "Phòng Kỹ thuật", "Trưởng nhóm"},
            };
            for (int i = 0; i < rows.length; i++) {
                Employee e = new Employee();
                e.setEmployeeCode(rows[i][0]);
                e.setFullName(rows[i][1]);
                e.setEmail(rows[i][2]);
                e.setDepartment(rows[i][3]);
                e.setPosition(rows[i][4]);
                e.setHireDate(LocalDate.of(2025, 1 + i * 2, 5 + i));
                employees.save(e);
            }
        }
    }

    private static Company company(String name, String description, String address) {
        Company c = new Company();
        c.setName(name);
        c.setDescription(description);
        c.setAddress(address);
        return c;
    }
}
