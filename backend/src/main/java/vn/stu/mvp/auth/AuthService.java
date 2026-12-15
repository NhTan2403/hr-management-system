package vn.stu.mvp.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.auth.AuthDtos.ChangePasswordRequest;
import vn.stu.mvp.auth.AuthDtos.GrantedPermission;
import vn.stu.mvp.auth.AuthDtos.LoginRequest;
import vn.stu.mvp.auth.AuthDtos.MeResponse;
import vn.stu.mvp.auth.AuthDtos.ProfileRequest;
import vn.stu.mvp.auth.AuthDtos.TokenResponse;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.common.UnauthorizedException;
import vn.stu.mvp.role.Role;
import vn.stu.mvp.role.RoleRepository;
import vn.stu.mvp.security.JwtService;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;
import vn.stu.mvp.user.UserResponse;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String SESSION_EXPIRED = "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.";

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final Duration refreshTokenTtl;
    private final SecureRandom random = new SecureRandom();

    private final LoginAttempts attempts;

    public AuthService(UserRepository userRepository, RoleRepository roleRepository,
                       RefreshTokenRepository refreshTokenRepository, PasswordEncoder passwordEncoder,
                       JwtService jwtService, @Value("${app.jwt.refresh-token-days}") long refreshTokenDays,
                       LoginAttempts attempts) {
        this.attempts = attempts;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenTtl = Duration.ofDays(refreshTokenDays);
    }

    @Transactional
    public TokenResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase();
        attempts.checkAllowed(email);
        User user = userRepository.findByEmail(email).orElse(null);
        // Sai email hay sai mật khẩu đều báo giống nhau để không lộ email nào có tài khoản.
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            attempts.failed(email);
            throw new UnauthorizedException("Email hoặc mật khẩu không đúng");
        }
        attempts.succeeded(email);
        if (user.getStatus() == EmployeeStatus.RESIGNED) {
            throw new UnauthorizedException("Tài khoản đã ngừng hoạt động do nhân viên đã nghỉ việc");
        }
        return issueTokens(user);
    }

    /** Mỗi refresh token chỉ dùng một lần: đổi xong là token cũ bị xóa (rotation). */
    @Transactional
    public TokenResponse refresh(String rawToken) {
        RefreshToken stored = refreshTokenRepository.findByTokenHash(sha256(rawToken))
                .orElseThrow(() -> new UnauthorizedException(SESSION_EXPIRED));
        User user = stored.getUser();
        refreshTokenRepository.delete(stored);
        if (user.getStatus() == EmployeeStatus.RESIGNED) {
            throw new UnauthorizedException(SESSION_EXPIRED);
        }
        if (stored.getExpiresAt().isBefore(Instant.now())) {
            throw new UnauthorizedException(SESSION_EXPIRED);
        }
        return issueTokens(user);
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken != null && !rawToken.isBlank()) {
            refreshTokenRepository.deleteByTokenHash(sha256(rawToken));
        }
    }

    @Transactional(readOnly = true)
    public MeResponse me(Long userId) {
        User user = currentUser(userId);
        List<Role> roles = roleRepository.findByUserIdWithPermissions(userId);
        boolean superAdmin = roles.stream().anyMatch(r -> Role.SUPER_ADMIN.equals(r.getName()));
        List<GrantedPermission> permissions = roles.stream()
                .flatMap(r -> r.getPermissions().stream())
                .map(p -> new GrantedPermission(p.getMethod(), p.getApiPath()))
                .distinct()
                .toList();
        return new MeResponse(UserResponse.from(user), superAdmin, permissions);
    }

    @Transactional
    public UserResponse updateProfile(Long userId, ProfileRequest request) {
        User user = currentUser(userId);
        if (request.dateOfBirth() != null && request.dateOfBirth().isAfter(java.time.LocalDate.now().minusYears(15))) {
            throw new BadRequestException("Nhân viên phải từ đủ 15 tuổi trở lên");
        }
        user.setName(request.name().trim());
        user.setGender(request.gender());
        user.setDateOfBirth(request.dateOfBirth());
        user.setPhone(Texts.trimToNull(request.phone()));
        user.setAddress(Texts.trimToNull(request.address()));
        user.setAvatar(Texts.trimToNull(request.avatar()));
        user.setMaritalStatus(request.maritalStatus());
        user.setIdNumber(Texts.trimToNull(request.idNumber()));
        user.setIdIssueDate(request.idIssueDate());
        user.setIdIssuePlace(Texts.trimToNull(request.idIssuePlace()));
        user.setTaxCode(Texts.trimToNull(request.taxCode()));
        user.setSocialInsuranceNo(Texts.trimToNull(request.socialInsuranceNo()));
        return UserResponse.from(userRepository.saveAndFlush(user));
    }

    /** Đổi mật khẩu xong thì đăng xuất mọi thiết bị, rồi cấp phiên mới cho thiết bị hiện tại. */
    @Transactional
    public TokenResponse changePassword(Long userId, ChangePasswordRequest request) {
        User user = currentUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new BadRequestException("Mật khẩu hiện tại không đúng");
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);
        refreshTokenRepository.deleteByUserId(userId);
        return issueTokens(user);
    }

    /** Dọn refresh token hết hạn mỗi ngày lúc 3 giờ sáng để bảng không phình to. */
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void cleanUpExpiredTokens() {
        int removed = refreshTokenRepository.deleteExpired(Instant.now());
        if (removed > 0) log.info("Đã xóa {} refresh token hết hạn", removed);
    }

    private User currentUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Tài khoản không còn tồn tại"));
    }

    private TokenResponse issueTokens(User user) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokenRepository.save(
                new RefreshToken(sha256(refreshToken), user, Instant.now().plus(refreshTokenTtl)));
        return new TokenResponse(jwtService.createAccessToken(user), refreshToken, jwtService.accessTokenSeconds());
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
