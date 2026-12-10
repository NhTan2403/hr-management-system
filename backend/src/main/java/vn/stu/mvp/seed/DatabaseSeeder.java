package vn.stu.mvp.seed;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import vn.stu.mvp.permission.Permission;
import vn.stu.mvp.permission.PermissionRepository;
import vn.stu.mvp.role.Role;
import vn.stu.mvp.role.RoleRepository;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Chạy mỗi lần khởi động, chỉ thêm thứ còn thiếu:
 * 1. Quyền trong {@link PermissionCatalog}; quyền mới tạo được cấp cho các vai trò mặc định theo danh mục.
 * 2. Bốn vai trò SUPER_ADMIN, HR, MANAGER, USER (đã có thì giữ nguyên quyền quản trị viên đã chỉnh).
 * 3. Tài khoản quản trị đầu tiên khi bảng users còn trống; có ADMIN_RESET_PASSWORD thì đặt lại / tạo tài khoản
 *    quản trị ADMIN_EMAIL (xem {@link AdminPasswordReset}).
 * 4. Dữ liệu mẫu nếu bật SEED_SAMPLE_DATA (xem {@link SampleDataSeeder}); hợp đồng mẫu thêm riêng khi bảng hợp đồng trống.
 */
@Component
public class DatabaseSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DatabaseSeeder.class);

    private static final Map<String, String> ROLE_DESCRIPTIONS = Map.of(
            Role.SUPER_ADMIN, "Quản trị viên: toàn quyền hệ thống",
            PermissionCatalog.HR, "Phòng nhân sự: hồ sơ, tổ chức, nghỉ phép và các nghiệp vụ nhân sự",
            PermissionCatalog.MANAGER, "Trưởng phòng: xem hồ sơ và xử lý nghiệp vụ của nhân viên phòng mình",
            Role.USER, "Nhân viên: trang của tôi, danh bạ, sơ đồ tổ chức");

    private final PermissionRepository permissions;
    private final RoleRepository roles;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final SampleDataSeeder sampleData;
    private final vn.stu.mvp.attendance.ShiftRepository shifts;
    private final SampleTimeSeeder sampleTime;
    private final SampleDecisionSeeder sampleDecisions;
    private final SamplePayrollSeeder samplePayroll;
    private final SampleRewardSeeder sampleRewards;
    private final SampleAnnouncementSeeder sampleAnnouncements;
    private final SampleAssetSeeder sampleAssets;
    private final AdminPasswordReset adminReset;
    private final String adminResetPassword;
    private final String adminEmail;
    private final String adminPassword;
    private final boolean sampleDataEnabled;
    private final org.springframework.transaction.support.TransactionTemplate tx;

    public DatabaseSeeder(PermissionRepository permissions, RoleRepository roles, UserRepository users,
                          PasswordEncoder passwordEncoder, SampleDataSeeder sampleData,
                          vn.stu.mvp.attendance.ShiftRepository shifts, SampleTimeSeeder sampleTime,
                          SampleDecisionSeeder sampleDecisions, SamplePayrollSeeder samplePayroll,
                          SampleRewardSeeder sampleRewards, SampleAnnouncementSeeder sampleAnnouncements,
                          SampleAssetSeeder sampleAssets,
                          AdminPasswordReset adminReset,
                          @Value("${app.seed.admin-reset-password:}") String adminResetPassword,
                          @Value("${app.seed.admin-email}") String adminEmail,
                          @Value("${app.seed.admin-password:}") String adminPassword,
                          @Value("${app.seed.sample-data:false}") boolean sampleDataEnabled,
                          org.springframework.transaction.PlatformTransactionManager txManager) {
        this.tx = new org.springframework.transaction.support.TransactionTemplate(txManager);
        this.permissions = permissions;
        this.roles = roles;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.sampleData = sampleData;
        this.shifts = shifts;
        this.sampleTime = sampleTime;
        this.sampleDecisions = sampleDecisions;
        this.samplePayroll = samplePayroll;
        this.sampleRewards = sampleRewards;
        this.sampleAnnouncements = sampleAnnouncements;
        this.sampleAssets = sampleAssets;
        this.adminReset = adminReset;
        this.adminResetPassword = adminResetPassword;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.sampleDataEnabled = sampleDataEnabled;
    }

    /**
     * Phần bắt buộc (quyền, vai trò, quản trị viên, ca mặc định) chạy trong một transaction. Dữ liệu mẫu chạy sau, khi
     * phần đó đã ghi xong: mỗi gói một transaction riêng, gói lỗi không ảnh hưởng phần bắt buộc và các gói khác.
     */
    @Override
    public void run(ApplicationArguments args) {
        tx.executeWithoutResult(status -> seedRequired());
        if (sampleDataEnabled) {
            samplePackage("tổ chức – nhân sự", sampleData::seed);
            samplePackage("hợp đồng", sampleData::seedContracts);
            samplePackage("chấm công – nghỉ phép", sampleTime::seed);
            samplePackage("quyết định nhân sự", sampleDecisions::seed);
            samplePackage("khen thưởng – vi phạm", sampleRewards::seed);
            samplePackage("kỳ lương", samplePayroll::seed);
            samplePackage("nội quy – thông báo", sampleAnnouncements::seed);
            samplePackage("tài sản", sampleAssets::seed);
        }
    }

    private void seedRequired() {
        List<PermissionCatalog.Entry> catalog = PermissionCatalog.all();
        Set<String> created = seedPermissions(catalog);
        List<Permission> all = permissions.findAll();
        for (String roleName : List.of(Role.SUPER_ADMIN, PermissionCatalog.HR, PermissionCatalog.MANAGER, Role.USER)) {
            seedRole(roleName, catalog, all, created);
        }
        seedAdmin();
        adminReset.apply(adminEmail, adminResetPassword);
        seedDefaultShift();
    }

    private static void samplePackage(String name, Runnable seed) {
        try {
            seed.run();
        } catch (RuntimeException e) {
            log.warn("Gói dữ liệu mẫu \"{}\" lỗi, đã hoàn tác gói này và bỏ qua: {}", name, e.getMessage());
        }
    }

    /** Thêm quyền còn thiếu; trả về khóa "METHOD path" của các quyền vừa tạo. */
    private Set<String> seedPermissions(List<PermissionCatalog.Entry> catalog) {
        Set<String> created = new LinkedHashSet<>();
        for (PermissionCatalog.Entry e : catalog) {
            if (!permissions.existsByApiPathAndMethod(e.apiPath(), e.method())) {
                permissions.save(new Permission(e.name(), e.apiPath(), e.method(), e.module()));
                created.add(key(e.method(), e.apiPath()));
            }
        }
        return created;
    }

    /**
     * Vai trò chưa có: tạo với đủ quyền mặc định. Vai trò đã có: chỉ thêm các quyền vừa tạo lần này
     * (quyền cũ mà quản trị viên đã gỡ thì không cấp lại).
     */
    private void seedRole(String name, List<PermissionCatalog.Entry> catalog, List<Permission> all, Set<String> created) {
        Set<String> wanted = catalog.stream()
                .filter(e -> Role.SUPER_ADMIN.equals(name) || e.roles().contains(name))
                .map(e -> key(e.method(), e.apiPath()))
                .collect(Collectors.toSet());
        Role role = roles.findByName(name).orElse(null);
        if (role == null) {
            role = new Role();
            role.setName(name);
            role.setDescription(ROLE_DESCRIPTIONS.get(name));
            role.setPermissions(all.stream().filter(p -> wanted.contains(key(p.getMethod(), p.getApiPath())))
                    .collect(Collectors.toCollection(LinkedHashSet::new)));
            roles.save(role);
            return;
        }
        List<Permission> toAdd = new ArrayList<>();
        for (Permission p : all) {
            String k = key(p.getMethod(), p.getApiPath());
            if (created.contains(k) && wanted.contains(k)) toAdd.add(p);
        }
        if (!toAdd.isEmpty()) {
            role.getPermissions().addAll(toAdd);
            roles.save(role);
        }
    }

    /** Hệ thống mới chưa có ca nào: tạo ca hành chính để nhân viên chấm công được ngay (Phòng nhân sự sửa sau). */
    private void seedDefaultShift() {
        if (shifts.count() > 0) return;
        vn.stu.mvp.attendance.Shift s = new vn.stu.mvp.attendance.Shift();
        s.setCode("HC");
        s.setName("Hành chính");
        s.setStartTime(java.time.LocalTime.of(8, 0));
        s.setEndTime(java.time.LocalTime.of(17, 0));
        s.setBreakMinutes(60);
        s.setLateGraceMinutes(5);
        shifts.save(s);
    }

    private static String key(String method, String path) {
        return method + " " + path;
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
}
