package vn.stu.mvp.security;

import java.util.List;
import java.util.function.Supplier;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import vn.stu.mvp.permission.Permission;
import vn.stu.mvp.role.Role;
import vn.stu.mvp.role.RoleRepository;

/**
 * Phân quyền động: người dùng được gọi API khi một trong các vai trò của họ có quyền
 * khớp (phương thức + đường dẫn). Vai trò và quyền đọc từ cơ sở dữ liệu ở mỗi request,
 * nên quản trị viên đổi quyền là có hiệu lực ngay, không cần đăng nhập lại.
 */
@Component
public class PermissionAuthorizationManager implements AuthorizationManager<RequestAuthorizationContext> {

    private final RoleRepository roleRepository;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public PermissionAuthorizationManager(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @Override
    public AuthorizationDecision authorize(Supplier<? extends Authentication> authentication,
                                           RequestAuthorizationContext context) {
        if (!(authentication.get() instanceof JwtAuthenticationToken token) || !token.isAuthenticated()) {
            return new AuthorizationDecision(false);
        }
        List<Role> roles = roleRepository.findByUserIdWithPermissions(JwtService.userId(token.getToken()));
        String method = context.getRequest().getMethod();
        String path = context.getRequest().getRequestURI();
        return new AuthorizationDecision(isAllowed(roles, method, path));
    }

    boolean isAllowed(List<Role> roles, String method, String path) {
        for (Role role : roles) {
            if (Role.SUPER_ADMIN.equals(role.getName())) return true;
            for (Permission permission : role.getPermissions()) {
                if (permission.getMethod().equalsIgnoreCase(method)
                        && pathMatcher.match(permission.getApiPath(), path)) {
                    return true;
                }
            }
        }
        return false;
    }
}
