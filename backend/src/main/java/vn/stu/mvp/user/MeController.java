package vn.stu.mvp.user;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.stu.mvp.security.JwtService;

/** Trang "Của tôi": hồ sơ đầy đủ của người đang đăng nhập. Sửa thông tin cá nhân qua PUT /api/auth/me. */
@RestController
public class MeController {

    private final UserService service;

    public MeController(UserService service) {
        this.service = service;
    }

    @GetMapping("/api/me/profile")
    public UserResponse profile(@AuthenticationPrincipal Jwt jwt) {
        return service.me(JwtService.userId(jwt));
    }
}
