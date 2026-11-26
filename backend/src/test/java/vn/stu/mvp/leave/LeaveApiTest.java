package vn.stu.mvp.leave;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.stu.mvp.ApiTestSupport;

class LeaveApiTest extends ApiTestSupport {

    String admin;
    String user;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
        user = newUserToken();
    }

    private static String body(LocalDate start, LocalDate end) {
        return "{\"type\":\"ANNUAL\",\"startDate\":\"%s\",\"endDate\":\"%s\",\"reason\":\"Về quê\"}"
                .formatted(start, end);
    }

    private long submit(String token, LocalDate start, LocalDate end) throws Exception {
        return id(mvc.perform(as(json(post("/api/me/leaves"), body(start, end)), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn());
    }

    /** Luồng chính: nhân viên gửi đơn → người duyệt thấy và duyệt → nhân viên thấy kết quả. */
    @Test
    void submitApproveAndSeeResult() throws Exception {
        LocalDate start = LocalDate.now().plusDays(3);
        long id = submit(user, start, start.plusDays(1));

        mvc.perform(as(get("/api/me/leaves"), user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.result[0].days").value(2));

        mvc.perform(as(get("/api/leaves?status=PENDING"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[?(@.id==" + id + ")]").isNotEmpty());

        mvc.perform(as(json(put("/api/leaves/" + id + "/approve"), "{\"note\":\"Đồng ý\"}"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewNote").value("Đồng ý"))
                .andExpect(jsonPath("$.reviewedBy.email").value(ADMIN_EMAIL));

        // Đã xử lý thì không duyệt lại, không rút được nữa
        mvc.perform(as(put("/api/leaves/" + id + "/reject"), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(delete("/api/me/leaves/" + id), user)).andExpect(status().isBadRequest());

        mvc.perform(as(get("/api/me/leaves/summary"), user))
                .andExpect(jsonPath("$.approved").value(1))
                .andExpect(jsonPath("$.pending").value(0));
    }

    @Test
    void validatesDates() throws Exception {
        LocalDate start = LocalDate.now().plusDays(5);
        mvc.perform(as(json(post("/api/me/leaves"), body(start, start.minusDays(1))), user))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/me/leaves"), body(LocalDate.now().minusDays(1), start)), user))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/me/leaves"), body(start, start.plusDays(40))), user))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/me/leaves"), "{\"type\":\"ANNUAL\",\"reason\":\"\"}"), user))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.startDate").exists())
                .andExpect(jsonPath("$.errors.reason").exists());

        submit(user, start, start.plusDays(2));
        // Trùng khoảng ngày với đơn đang chờ
        mvc.perform(as(json(post("/api/me/leaves"), body(start.plusDays(1), start.plusDays(4))), user))
                .andExpect(status().isConflict());
    }

    @Test
    void usersOnlyTouchTheirOwnRequestsAndCannotReview() throws Exception {
        LocalDate start = LocalDate.now().plusDays(10);
        long id = submit(user, start, start);
        String other = newUserToken();

        mvc.perform(as(delete("/api/me/leaves/" + id), other)).andExpect(status().isNotFound());
        mvc.perform(as(get("/api/me/leaves"), other)).andExpect(jsonPath("$.meta.total").value(0));
        // Vai trò USER mặc định không có quyền xem/duyệt đơn của người khác
        mvc.perform(as(get("/api/leaves"), user)).andExpect(status().isForbidden());
        mvc.perform(as(put("/api/leaves/" + id + "/approve"), user)).andExpect(status().isForbidden());

        mvc.perform(as(delete("/api/me/leaves/" + id), user)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/leaves/" + id), admin)).andExpect(status().isNotFound());
    }

    @Test
    void reviewerCannotApproveOwnRequest() throws Exception {
        LocalDate start = LocalDate.now().plusDays(20);
        long id = submit(admin, start, start);
        mvc.perform(as(put("/api/leaves/" + id + "/approve"), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(delete("/api/me/leaves/" + id), admin)).andExpect(status().isNoContent());
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(get("/api/me/leaves")).andExpect(status().isUnauthorized());
    }
}
