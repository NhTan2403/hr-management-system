package vn.stu.mvp.auth;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;
import vn.stu.mvp.ApiTestSupport;

class AuthApiTest extends ApiTestSupport {

    @Test
    void loginReturnsTokensAndMeDescribesTheAdmin() throws Exception {
        mvc.perform(as(get("/api/auth/me"), adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.email").value(ADMIN_EMAIL))
                .andExpect(jsonPath("$.user.password").doesNotExist())
                .andExpect(jsonPath("$.superAdmin").value(true))
                .andExpect(jsonPath("$.user.roles[*].name", hasItem("SUPER_ADMIN")));
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSame401() throws Exception {
        String expected = "Email hoặc mật khẩu không đúng";
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"admin@example.com\",\"password\":\"sai-mat-khau\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(expected));
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"khong-co@example.com\",\"password\":\"sai-mat-khau\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(expected));
    }

    @Test
    void protectedApiNeedsAToken() throws Exception {
        mvc.perform(get("/api/employees"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").exists());
        mvc.perform(as(get("/api/employees"), "khong-phai-token"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void selfRegistrationIsDisabled() throws Exception {
        // Không còn tự đăng ký: chưa đăng nhập thì gọi vào là 401, không tạo được tài khoản
        mvc.perform(json(post("/api/auth/register"),
                        "{\"name\":\"Người Lạ\",\"email\":\"%s\",\"password\":\"%s\"}".formatted(uniqueEmail(), USER_PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCreatesAccountWithValidationAndUniqueEmail() throws Exception {
        String admin = adminToken();
        mvc.perform(as(json(post("/api/users"), "{\"name\":\"\",\"email\":\"khong-phai-email\",\"password\":\"ngan\"}"), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());

        String email = uniqueEmail();
        createUser(email);
        mvc.perform(as(json(post("/api/users"),
                        "{\"name\":\"Trùng\",\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, USER_PASSWORD)), admin))
                .andExpect(status().isConflict());
    }

    @Test
    void adminCreatedAccountMustChangePasswordOnFirstLogin() throws Exception {
        // Tài khoản quản trị khởi tạo không bị bắt đổi
        mvc.perform(as(get("/api/auth/me"), adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(false));

        String email = uniqueEmail();
        createUser(email);
        String token = read(loginTemp(email, USER_PASSWORD), "$.accessToken");
        mvc.perform(as(get("/api/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(true));

        MvcResult changed = mvc.perform(as(json(post("/api/auth/change-password"),
                        "{\"currentPassword\":\"%s\",\"newPassword\":\"mat-khau-rieng-789\"}".formatted(USER_PASSWORD)), token))
                .andExpect(status().isOk())
                .andReturn();
        mvc.perform(as(get("/api/auth/me"), read(changed, "$.accessToken")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.mustChangePassword").value(false));
        // Đăng nhập lại bằng mật khẩu mới vẫn không bị bắt đổi nữa
        mvc.perform(as(get("/api/auth/me"), read(login(email, "mat-khau-rieng-789"), "$.accessToken")))
                .andExpect(jsonPath("$.user.mustChangePassword").value(false));
    }

    @Test
    void newUserCanOnlyView() throws Exception {
        String token = newUserToken();
        mvc.perform(as(get("/api/auth/me"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.superAdmin").value(false))
                .andExpect(jsonPath("$.user.roles[0].name").value("USER"));
        // Nhân viên chỉ xem được danh bạ, phòng ban, vị trí (sơ đồ tổ chức)
        mvc.perform(as(get("/api/auth/me"), token))
                .andExpect(jsonPath("$.permissions.length()").value(5))
                .andExpect(jsonPath("$.permissions[?(@.method != 'GET')]").isEmpty());
        mvc.perform(as(get("/api/directory"), token)).andExpect(status().isOk());
        mvc.perform(as(get("/api/departments/tree"), token)).andExpect(status().isOk());
        mvc.perform(as(json(post("/api/departments"), "{\"code\":\"X\",\"name\":\"X\"}"), token))
                .andExpect(status().isForbidden());
        mvc.perform(as(get("/api/dashboard"), token)).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/companies"), token)).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/users"), token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").exists());
        mvc.perform(as(json(post("/api/companies"), "{\"name\":\"Không được tạo\"}"), token))
                .andExpect(status().isForbidden());
    }

    @Test
    void refreshTokenWorksOnceThenIsRejected() throws Exception {
        String refreshToken = read(login(ADMIN_EMAIL, ADMIN_PASSWORD), "$.refreshToken");
        String body = "{\"refreshToken\":\"%s\"}".formatted(refreshToken);

        MvcResult refreshed = mvc.perform(json(post("/api/auth/refresh"), body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andReturn();
        mvc.perform(as(get("/api/auth/me"), read(refreshed, "$.accessToken"))).andExpect(status().isOk());

        // Token cũ đã bị thay thế nên không dùng lại được
        mvc.perform(json(post("/api/auth/refresh"), body)).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutInvalidatesTheRefreshToken() throws Exception {
        String refreshToken = read(login(ADMIN_EMAIL, ADMIN_PASSWORD), "$.refreshToken");
        String body = "{\"refreshToken\":\"%s\"}".formatted(refreshToken);
        mvc.perform(json(post("/api/auth/logout"), body)).andExpect(status().isNoContent());
        mvc.perform(json(post("/api/auth/refresh"), body)).andExpect(status().isUnauthorized());
        // Đăng xuất lần nữa (hoặc không gửi gì) vẫn thành công
        mvc.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
    }

    @Test
    void userUpdatesOwnProfileAndChangesPassword() throws Exception {
        String email = uniqueEmail();
        createUser(email);
        MvcResult session = login(email, USER_PASSWORD);
        String token = read(session, "$.accessToken");
        String oldRefresh = read(session, "$.refreshToken");

        mvc.perform(as(json(put("/api/auth/me"),
                        "{\"name\":\"Tên Mới\",\"age\":30,\"gender\":\"FEMALE\",\"address\":\"Đà Nẵng\"}"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Tên Mới"))
                .andExpect(jsonPath("$.gender").value("FEMALE"));

        mvc.perform(as(json(post("/api/auth/change-password"),
                        "{\"currentPassword\":\"sai\",\"newPassword\":\"mat-khau-moi-456\"}"), token))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/auth/change-password"),
                        "{\"currentPassword\":\"%s\",\"newPassword\":\"mat-khau-moi-456\"}".formatted(USER_PASSWORD)), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refreshToken").isString());

        // Phiên cũ bị thu hồi, mật khẩu cũ không còn dùng được
        mvc.perform(json(post("/api/auth/refresh"), "{\"refreshToken\":\"%s\"}".formatted(oldRefresh)))
                .andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, USER_PASSWORD)))
                .andExpect(status().isUnauthorized());
        login(email, "mat-khau-moi-456");
    }

    /** Còn mật khẩu tạm: chỉ xem thông tin của mình, đổi mật khẩu, đăng xuất; API khác 403 MUST_CHANGE_PASSWORD. */
    @Test
    void temporaryPasswordIsBlockedOnServer() throws Exception {
        String email = uniqueEmail();
        createUser(email);
        MvcResult first = loginTemp(email, USER_PASSWORD);
        String token = read(first, "$.accessToken");
        mvc.perform(as(get("/api/me/profile"), token)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MUST_CHANGE_PASSWORD"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("mật khẩu tạm")));
        mvc.perform(as(get("/api/directory"), token)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MUST_CHANGE_PASSWORD"));
        mvc.perform(as(json(post("/api/me/leaves"), "{}"), token)).andExpect(status().isForbidden());
        mvc.perform(as(get("/api/auth/me"), token)).andExpect(status().isOk());
        // Không có token vẫn là 401 như cũ
        mvc.perform(get("/api/me/profile")).andExpect(status().isUnauthorized());

        mvc.perform(as(json(post("/api/auth/change-password"),
                        "{\"currentPassword\":\"%s\",\"newPassword\":\"mat-khau-rieng-456\"}".formatted(USER_PASSWORD)), token))
                .andExpect(status().isOk());
        // Đổi xong dùng được ngay, kể cả access token cũ (cờ đọc từ cơ sở dữ liệu)
        mvc.perform(as(get("/api/me/profile"), token)).andExpect(status().isOk());

        // Đăng xuất vẫn được khi còn mật khẩu tạm
        String email2 = uniqueEmail();
        createUser(email2);
        MvcResult second = loginTemp(email2, USER_PASSWORD);
        mvc.perform(as(json(post("/api/auth/logout"), "{\"refreshToken\":\"%s\"}".formatted((String) read(second, "$.refreshToken"))),
                (String) read(second, "$.accessToken"))).andExpect(status().is2xxSuccessful());
    }
}
