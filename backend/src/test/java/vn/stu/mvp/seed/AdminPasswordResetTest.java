package vn.stu.mvp.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.seed.AdminPasswordReset.Outcome;
import vn.stu.mvp.user.UserRepository;

/** Đặt lại mật khẩu quản trị qua biến môi trường ADMIN_RESET_PASSWORD (gọi trực tiếp như lúc khởi động). */
class AdminPasswordResetTest extends ApiTestSupport {

    static final String NEW_PASSWORD = "MatKhauKhoiPhuc@2026";

    @Autowired
    AdminPasswordReset reset;
    @Autowired
    UserRepository users;

    @Test
    void withoutTheVariableNothingChanges() throws Exception {
        String email = uniqueEmail();
        createUser(email);
        assertThat(reset.apply(email, null)).isEqualTo(Outcome.NOT_REQUESTED);
        assertThat(reset.apply(email, "")).isEqualTo(Outcome.NOT_REQUESTED);
        // Mật khẩu cũ vẫn dùng được, không thành quản trị viên
        String token = read(login(email, USER_PASSWORD), "$.accessToken");
        mvc.perform(as(get("/api/auth/me"), token)).andExpect(jsonPath("$.superAdmin").value(false));
    }

    /** Tài khoản đã có (kể cả đã nghỉ việc): đặt mật khẩu mới, thành SUPER_ADMIN, phải đổi mật khẩu, phiên cũ bị hủy. */
    @Test
    void existingAccountIsResetOnceAndReactivated() throws Exception {
        String email = uniqueEmail();
        long id = id(createUser(email));
        String oldRefresh = read(login(email, USER_PASSWORD), "$.refreshToken");
        mvc.perform(as(json(put("/api/users/" + id + "/status"),
                        "{\"status\":\"RESIGNED\",\"date\":\"%s\",\"reason\":\"Thử\"}".formatted(LocalDate.now())), adminToken()))
                .andExpect(status().isOk());

        assertThat(reset.apply("  " + email.toUpperCase() + " ", NEW_PASSWORD)).isEqualTo(Outcome.RESET);

        mvc.perform(json(post("/api/auth/refresh"), "{\"refreshToken\":\"%s\"}".formatted(oldRefresh)))
                .andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, USER_PASSWORD)))
                .andExpect(status().isUnauthorized());
        String token = read(loginTemp(email, NEW_PASSWORD), "$.accessToken");
        mvc.perform(as(get("/api/auth/me"), token))
                .andExpect(jsonPath("$.superAdmin").value(true))
                .andExpect(jsonPath("$.user.mustChangePassword").value(true))
                .andExpect(jsonPath("$.user.status").value("ACTIVE"));

        // Đổi mật khẩu rồi máy chủ khởi động lại mà biến vẫn còn: không đặt lại lần nữa
        mvc.perform(as(json(post("/api/auth/change-password"),
                        "{\"currentPassword\":\"%s\",\"newPassword\":\"MatKhauRieng@99\"}".formatted(NEW_PASSWORD)), token))
                .andExpect(status().isOk());
        assertThat(reset.apply(email, NEW_PASSWORD)).isEqualTo(Outcome.ALREADY_APPLIED);
        login(email, "MatKhauRieng@99");
        // Một giá trị mới thì áp dụng được
        assertThat(reset.apply(email, NEW_PASSWORD + "x")).isEqualTo(Outcome.RESET);
    }

    @Test
    void missingAccountIsCreatedAsSuperAdmin() throws Exception {
        String email = uniqueEmail();
        assertThat(reset.apply(email, NEW_PASSWORD)).isEqualTo(Outcome.CREATED);
        String token = read(loginTemp(email, NEW_PASSWORD), "$.accessToken");
        mvc.perform(as(get("/api/auth/me"), token))
                .andExpect(jsonPath("$.superAdmin").value(true))
                .andExpect(jsonPath("$.user.mustChangePassword").value(true));
    }

    @Test
    void invalidValuesAreIgnoredWithoutFailing() {
        String email = uniqueEmail();
        assertThat(reset.apply(email, "ngan")).isEqualTo(Outcome.INVALID);
        assertThat(reset.apply(email, "x".repeat(73))).isEqualTo(Outcome.INVALID);
        assertThat(reset.apply("khong-phai-email", NEW_PASSWORD)).isEqualTo(Outcome.INVALID);
        assertThat(reset.apply("", NEW_PASSWORD)).isEqualTo(Outcome.INVALID);
        assertThat(users.findByEmail(email)).isEmpty();
    }
}
