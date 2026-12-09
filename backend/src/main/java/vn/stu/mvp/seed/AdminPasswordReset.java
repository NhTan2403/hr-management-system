package vn.stu.mvp.seed;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.auth.RefreshTokenRepository;
import vn.stu.mvp.role.Role;
import vn.stu.mvp.role.RoleRepository;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Lấy lại quyền quản trị khi không còn đăng nhập được (ví dụ cơ sở dữ liệu cũ chưa có tài khoản quản trị nào):
 * đặt biến môi trường ADMIN_EMAIL và ADMIN_RESET_PASSWORD rồi khởi động lại backend.
 * <ul>
 *   <li>Đã có tài khoản email đó: đặt mật khẩu mới, bắt đổi mật khẩu ở lần đăng nhập sau, thêm vai trò SUPER_ADMIN,
 *       đưa về trạng thái đang làm việc, đăng xuất mọi phiên cũ.</li>
 *   <li>Chưa có: tạo tài khoản SUPER_ADMIN với mật khẩu đó, bắt đổi mật khẩu ở lần đăng nhập đầu.</li>
 * </ul>
 * Mỗi giá trị chỉ áp dụng một lần (lưu chuỗi băm vào system_settings): máy chủ khởi động lại mà quên xóa biến
 * cũng không đặt lại mật khẩu lần nữa. Muốn đặt lại tiếp thì dùng một giá trị khác.
 * Log chỉ ghi email, không bao giờ ghi mật khẩu.
 */
@Component
public class AdminPasswordReset {

    public enum Outcome { NOT_REQUESTED, INVALID, ALREADY_APPLIED, RESET, CREATED }

    static final int MIN_LENGTH = 8;
    static final int MAX_LENGTH = 72;
    private static final String KEY_PREFIX = "admin-reset:";
    private static final Logger log = LoggerFactory.getLogger(AdminPasswordReset.class);

    private final UserRepository users;
    private final RoleRepository roles;
    private final RefreshTokenRepository refreshTokens;
    private final SystemSettingRepository settings;
    private final PasswordEncoder passwordEncoder;

    public AdminPasswordReset(UserRepository users, RoleRepository roles, RefreshTokenRepository refreshTokens,
                              SystemSettingRepository settings, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.roles = roles;
        this.refreshTokens = refreshTokens;
        this.settings = settings;
        this.passwordEncoder = passwordEncoder;
    }

    /** Không ném lỗi: giá trị sai chỉ ghi log để ứng dụng vẫn khởi động được. */
    @Transactional
    public Outcome apply(String rawEmail, String password) {
        if (password == null || password.isEmpty()) return Outcome.NOT_REQUESTED;
        String email = rawEmail == null ? "" : rawEmail.trim().toLowerCase();
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            log.error("Có ADMIN_RESET_PASSWORD nhưng ADMIN_EMAIL trống hoặc sai định dạng: bỏ qua, không đặt lại mật khẩu nào");
            return Outcome.INVALID;
        }
        if (password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            log.error("ADMIN_RESET_PASSWORD phải từ {} đến {} ký tự: bỏ qua, chưa đặt lại mật khẩu cho {}",
                    MIN_LENGTH, MAX_LENGTH, email);
            return Outcome.INVALID;
        }
        String key = KEY_PREFIX + email;
        SystemSetting applied = settings.findById(key).orElse(null);
        if (applied != null && passwordEncoder.matches(password, applied.getValue())) {
            log.warn("ADMIN_RESET_PASSWORD đã được dùng cho {} trước đây nên không đặt lại nữa. "
                    + "Hãy xóa biến ADMIN_RESET_PASSWORD khỏi môi trường", email);
            return Outcome.ALREADY_APPLIED;
        }
        Role superAdmin = roles.findByName(Role.SUPER_ADMIN).orElseThrow();
        User user = users.findByEmail(email).orElse(null);
        Outcome outcome;
        if (user == null) {
            user = new User();
            user.setName("Quản trị viên");
            user.setEmail(email);
            outcome = Outcome.CREATED;
        } else {
            outcome = Outcome.RESET;
            if (user.getStatus() != EmployeeStatus.ACTIVE) {
                user.setStatus(EmployeeStatus.ACTIVE);
                user.setResignDate(null);
                user.setResignReason(null);
            }
        }
        user.setPassword(passwordEncoder.encode(password));
        user.setMustChangePassword(true);
        user.getRoles().add(superAdmin);
        users.save(user);
        if (outcome == Outcome.RESET) refreshTokens.deleteByUserId(user.getId());
        String hash = passwordEncoder.encode(password);
        if (applied == null) settings.save(new SystemSetting(key, hash));
        else applied.set(hash);
        log.warn("{} tài khoản quản trị {} bằng ADMIN_RESET_PASSWORD (vai trò SUPER_ADMIN, phải đổi mật khẩu ở lần đăng nhập tới). "
                + "Đăng nhập xong hãy xóa biến ADMIN_RESET_PASSWORD; giá trị này sẽ không được áp dụng lại",
                outcome == Outcome.CREATED ? "Đã tạo" : "Đã đặt lại mật khẩu cho", email);
        return outcome;
    }
}
