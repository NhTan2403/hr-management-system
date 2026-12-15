package vn.stu.mvp;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

/** Nền chung cho test API: chạy cả ứng dụng với H2, đăng nhập thật để lấy token. */
@SpringBootTest
@AutoConfigureMockMvc
public abstract class ApiTestSupport {

    protected static final String ADMIN_EMAIL = "admin@example.com";
    protected static final String ADMIN_PASSWORD = "test-admin-password";
    protected static final String USER_PASSWORD = "mat-khau-thu-123";
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected vn.stu.mvp.user.UserRepository userRepository;

    /**
     * Đăng nhập như người đã đổi xong mật khẩu tạm (bỏ cờ must_change_password trước), để test nghiệp vụ khác không
     * bị chặn bởi MustChangePasswordFilter. Test luồng mật khẩu tạm dùng loginTemp.
     */
    protected MvcResult login(String email, String password) throws Exception {
        userRepository.findByEmail(email.trim().toLowerCase()).filter(u -> u.isMustChangePassword()).ifPresent(u -> {
            u.setMustChangePassword(false);
            userRepository.saveAndFlush(u);
        });
        return loginTemp(email, password);
    }

    /** Đăng nhập giữ nguyên trạng thái mật khẩu tạm. */
    protected MvcResult loginTemp(String email, String password) throws Exception {
        return mvc.perform(json(post("/api/auth/login"),
                        "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
    }

    protected String adminToken() throws Exception {
        return read(login(ADMIN_EMAIL, ADMIN_PASSWORD), "$.accessToken");
    }

    /** Quản trị viên tạo một tài khoản nhân viên mới (vai trò USER) rồi đăng nhập bằng tài khoản đó. */
    protected String newUserToken() throws Exception {
        String email = uniqueEmail();
        createUser(email);
        return read(login(email, USER_PASSWORD), "$.accessToken");
    }

    /** Quản trị viên tạo tài khoản; không chọn vai trò nên tài khoản nhận vai trò USER. */
    protected MvcResult createUser(String email) throws Exception {
        return mvc.perform(as(json(post("/api/users"),
                        "{\"name\":\"Người Dùng Thử\",\"email\":\"%s\",\"password\":\"%s\"}"
                                .formatted(email, USER_PASSWORD)), adminToken()))
                .andExpect(status().isCreated())
                .andReturn();
    }

    protected static String uniqueEmail() {
        return "user" + SEQUENCE.incrementAndGet() + "-" + System.nanoTime() + "@example.com";
    }

    protected static String unique(String prefix) {
        return prefix + SEQUENCE.incrementAndGet();
    }

    protected static <B extends AbstractMockHttpServletRequestBuilder<B>> B json(B builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected static <B extends AbstractMockHttpServletRequestBuilder<B>> B as(B builder, String token) {
        return builder.header("Authorization", "Bearer " + token);
    }

    protected static <T> T read(MvcResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(), path);
    }

    protected static long id(MvcResult result) throws Exception {
        return ((Number) read(result, "$.id")).longValue();
    }
}
