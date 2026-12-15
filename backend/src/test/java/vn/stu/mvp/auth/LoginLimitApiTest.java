package vn.stu.mvp.auth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import vn.stu.mvp.ApiTestSupport;

/** Sai 5 lần thì khóa 15 phút theo email; email không tồn tại cũng vậy; hết hạn khóa thì đăng nhập lại được. */
class LoginLimitApiTest extends ApiTestSupport {

    @Autowired
    LoginAttempts attempts;

    Instant now = Instant.parse("2026-12-15T02:00:00Z");

    @BeforeEach
    void fixClock() {
        attempts.setClock(Clock.fixed(now, ZoneOffset.UTC));
    }

    @AfterEach
    void restore() {
        attempts.setClock(Clock.systemUTC());
        attempts.reset();
    }

    void advance(Duration d) {
        now = now.plus(d);
        attempts.setClock(Clock.fixed(now, ZoneOffset.UTC));
    }

    ResultActions attempt(String email, String password) throws Exception {
        return mvc.perform(json(post("/api/auth/login"), "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
    }

    @Test
    void locksAfterFiveFailuresThenUnlocks() throws Exception {
        String email = uniqueEmail();
        createUser(email);
        for (int i = 0; i < 4; i++) attempt(email, "sai-mat-khau-1").andExpect(status().isUnauthorized());
        attempt(email, "sai-mat-khau-1").andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(Matchers.containsString("15 phút")))
                .andExpect(header().string("Retry-After", "900"));
        // Đang khóa: đúng mật khẩu (viết hoa email) cũng bị từ chối, báo thời gian còn lại
        advance(Duration.ofMinutes(10));
        attempt(email.toUpperCase(), USER_PASSWORD).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.message").value(Matchers.containsString("5 phút")))
                .andExpect(jsonPath("$.retryAfterSeconds").value(300));
        advance(Duration.ofMinutes(5));
        attempt(email, USER_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void unknownEmailBehavesTheSame() throws Exception {
        String email = "khong-co-" + uniqueEmail();
        for (int i = 0; i < 4; i++) {
            attempt(email, "bat-ky-123").andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Email hoặc mật khẩu không đúng"));
        }
        attempt(email, "bat-ky-123").andExpect(status().isTooManyRequests());
    }

    @Test
    void successResetsAndOldFailuresExpire() throws Exception {
        String email = uniqueEmail();
        createUser(email);
        for (int i = 0; i < 4; i++) attempt(email, "sai-mat-khau-1").andExpect(status().isUnauthorized());
        attempt(email, USER_PASSWORD).andExpect(status().isOk()); // đúng thì xóa bộ đếm
        for (int i = 0; i < 4; i++) attempt(email, "sai-mat-khau-1").andExpect(status().isUnauthorized());
        advance(Duration.ofMinutes(16)); // 4 lần sai đã quá 15 phút, tính lại từ đầu
        for (int i = 0; i < 4; i++) attempt(email, "sai-mat-khau-1").andExpect(status().isUnauthorized());
        attempt(email, USER_PASSWORD).andExpect(status().isOk());
        // Khóa theo từng email: email khác không bị ảnh hưởng
        attempt(ADMIN_EMAIL, ADMIN_PASSWORD).andExpect(status().isOk());
    }
}
