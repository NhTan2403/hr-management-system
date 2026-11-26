package vn.stu.mvp.auth;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import vn.stu.mvp.auth.AuthDtos.ChangePasswordRequest;
import vn.stu.mvp.auth.AuthDtos.LoginRequest;
import vn.stu.mvp.auth.AuthDtos.LogoutRequest;
import vn.stu.mvp.auth.AuthDtos.MeResponse;
import vn.stu.mvp.auth.AuthDtos.ProfileRequest;
import vn.stu.mvp.auth.AuthDtos.RefreshRequest;
import vn.stu.mvp.auth.AuthDtos.RegisterRequest;
import vn.stu.mvp.auth.AuthDtos.TokenResponse;
import vn.stu.mvp.security.JwtService;
import vn.stu.mvp.user.UserResponse;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return service.register(request);
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return service.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody(required = false) LogoutRequest request) {
        service.logout(request == null ? null : request.refreshToken());
    }

    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return service.me(JwtService.userId(jwt));
    }

    @PutMapping("/me")
    public UserResponse updateProfile(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProfileRequest request) {
        return service.updateProfile(JwtService.userId(jwt), request);
    }

    @PostMapping("/change-password")
    public TokenResponse changePassword(@AuthenticationPrincipal Jwt jwt,
                                        @Valid @RequestBody ChangePasswordRequest request) {
        return service.changePassword(JwtService.userId(jwt), request);
    }
}
