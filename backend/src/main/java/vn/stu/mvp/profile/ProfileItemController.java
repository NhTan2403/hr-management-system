package vn.stu.mvp.profile;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import vn.stu.mvp.security.JwtService;
import vn.stu.mvp.user.UserService;

/**
 * Bảng con của hồ sơ: {kind} là bank-accounts, educations, work-histories, dependents, emergency-contacts.
 * - /api/users/{userId}/{kind}: Phòng nhân sự quản lý hồ sơ người khác (cần quyền).
 * - /api/me/{kind}: nhân viên tự quản lý của mình (chỉ cần đăng nhập).
 */
@RestController
public class ProfileItemController {

    private final ProfileItemService service;
    private final UserService users;

    public ProfileItemController(ProfileItemService service, UserService users) {
        this.service = service;
        this.users = users;
    }

    @GetMapping("/api/users/{userId}/{kind:bank-accounts|educations|work-histories|dependents|emergency-contacts}")
    public List<Map<String, Object>> list(@PathVariable Long userId, @PathVariable String kind,
                                          @AuthenticationPrincipal Jwt jwt) {
        return service.list(users.visibleUser(userId, JwtService.userId(jwt)), kind);
    }

    @PostMapping("/api/users/{userId}/{kind:bank-accounts|educations|work-histories|dependents|emergency-contacts}")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> create(@PathVariable Long userId, @PathVariable String kind, @RequestBody JsonNode body) {
        return service.create(users.get(userId), kind, body);
    }

    @PutMapping("/api/users/{userId}/{kind}/{itemId}")
    public Map<String, Object> update(@PathVariable Long userId, @PathVariable String kind, @PathVariable Long itemId,
                                      @RequestBody JsonNode body) {
        return service.update(users.get(userId), kind, itemId, body);
    }

    @DeleteMapping("/api/users/{userId}/{kind}/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long userId, @PathVariable String kind, @PathVariable Long itemId) {
        service.delete(users.get(userId), kind, itemId);
    }

    @GetMapping("/api/me/{kind:bank-accounts|educations|work-histories|dependents|emergency-contacts}")
    public List<Map<String, Object>> myList(@PathVariable String kind, @AuthenticationPrincipal Jwt jwt) {
        return service.list(users.get(JwtService.userId(jwt)), kind);
    }

    @PostMapping("/api/me/{kind:bank-accounts|educations|work-histories|dependents|emergency-contacts}")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> myCreate(@PathVariable String kind, @RequestBody JsonNode body,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.create(users.get(JwtService.userId(jwt)), kind, body);
    }

    @PutMapping("/api/me/{kind:bank-accounts|educations|work-histories|dependents|emergency-contacts}/{itemId}")
    public Map<String, Object> myUpdate(@PathVariable String kind, @PathVariable Long itemId, @RequestBody JsonNode body,
                                        @AuthenticationPrincipal Jwt jwt) {
        return service.update(users.get(JwtService.userId(jwt)), kind, itemId, body);
    }

    @DeleteMapping("/api/me/{kind:bank-accounts|educations|work-histories|dependents|emergency-contacts}/{itemId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void myDelete(@PathVariable String kind, @PathVariable Long itemId, @AuthenticationPrincipal Jwt jwt) {
        service.delete(users.get(JwtService.userId(jwt)), kind, itemId);
    }
}
