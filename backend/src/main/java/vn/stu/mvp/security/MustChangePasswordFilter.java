package vn.stu.mvp.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.stu.mvp.user.UserRepository;

/**
 * Tài khoản đang dùng mật khẩu tạm (must_change_password) chỉ được xem thông tin của mình, đổi mật khẩu, đăng xuất;
 * mọi API khác trả 403 kèm mã MUST_CHANGE_PASSWORD. Chặn ở máy chủ, không chỉ dựa vào giao diện.
 * Đọc cờ từ cơ sở dữ liệu mỗi request nên đổi mật khẩu xong là dùng được ngay, không cần đăng nhập lại.
 */
public class MustChangePasswordFilter extends OncePerRequestFilter {

    static final String CODE = "MUST_CHANGE_PASSWORD";
    static final String MESSAGE = "Bạn đang dùng mật khẩu tạm. Hãy đổi mật khẩu trước khi dùng các chức năng khác.";

    /** "METHOD đường dẫn" được phép khi còn mật khẩu tạm. */
    private static final Set<String> ALLOWED = Set.of(
            "GET /api/auth/me", "POST /api/auth/change-password", "POST /api/auth/logout", "POST /api/auth/refresh",
            "GET /api/version");

    private final UserRepository users;

    public MustChangePasswordFilter(UserRepository users) {
        this.users = users;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt && !allowed(request)) {
            Long id = JwtService.userId(jwt.getToken());
            if (users.findById(id).map(u -> u.isMustChangePassword()).orElse(false)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding("UTF-8");
                response.getWriter().write("{\"message\":\"" + MESSAGE + "\",\"code\":\"" + CODE + "\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private static boolean allowed(HttpServletRequest request) {
        String method = request.getMethod();
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if ("OPTIONS".equals(method)) return true;
        if ("GET".equals(method) && (path.startsWith("/uploads/") || path.startsWith("/api/files/"))) return true;
        return ALLOWED.contains(method + " " + path);
    }
}
