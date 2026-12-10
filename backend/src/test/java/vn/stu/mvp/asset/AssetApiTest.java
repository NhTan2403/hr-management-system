package vn.stu.mvp.asset;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.stu.mvp.ApiTestSupport;

/** Tài sản: thêm, cấp, thu hồi theo tình trạng, chặn cấp trùng / ngày sai, chặn nghỉ việc khi còn giữ, xóa, phân quyền. */
class AssetApiTest extends ApiTestSupport {

    String admin;
    String today;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
        today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString();
    }

    long employee(String code) throws Exception {
        return id(mvc.perform(as(json(post("/api/users"), "{\"name\":\"NV Tài sản %s\",\"employeeCode\":\"%s\",\"email\":\"%s\",\"password\":\"%s\",\"startDate\":\"2024-01-02\"}"
                .formatted(code, code, uniqueEmail(), USER_PASSWORD)), admin)).andExpect(status().isCreated()).andReturn());
    }

    String asset(String code, String status) {
        return "{\"code\":\"%s\",\"name\":\"Laptop Dell Latitude\",\"category\":\"Laptop\",\"serialNo\":\"SN-%s\",\"purchaseDate\":\"2025-03-01\",\"value\":22000000%s}"
                .formatted(code, code, status == null ? "" : ",\"status\":\"" + status + "\"");
    }

    @Test
    void assignReturnAndRules() throws Exception {
        String code = unique("TS-").toLowerCase();
        long emp = employee(unique("TSNV"));
        long other = employee(unique("TSNV"));
        long a = id(mvc.perform(as(json(post("/api/assets"), asset(code, null)), admin)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value(code.toUpperCase())).andExpect(jsonPath("$.status").value("AVAILABLE")).andReturn());
        mvc.perform(as(json(post("/api/assets"), asset(code.toUpperCase(), null)), admin)).andExpect(status().isBadRequest()); // trùng mã
        mvc.perform(as(json(put("/api/assets/" + a), asset(code, "ASSIGNED")), admin)).andExpect(status().isBadRequest());

        // Cấp: ngày trước ngày mua / sau hôm nay bị chặn
        mvc.perform(as(json(post("/api/assets/" + a + "/assign"), "{\"userId\":%d,\"assignedDate\":\"2025-02-01\"}".formatted(emp)), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/assets/" + a + "/assign"), "{\"userId\":%d,\"assignedDate\":\"2025-04-01\",\"note\":\"Kèm sạc\"}".formatted(emp)), admin))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.employee.id").value(emp));
        mvc.perform(as(get("/api/assets/" + a), admin)).andExpect(jsonPath("$.status").value("ASSIGNED")).andExpect(jsonPath("$.holder.id").value(emp));
        mvc.perform(as(json(post("/api/assets/" + a + "/assign"), "{\"userId\":%d,\"assignedDate\":\"%s\"}".formatted(other, today)), admin))
                .andExpect(status().isBadRequest()); // đang cấp
        mvc.perform(as(json(put("/api/assets/" + a), asset(code, "BROKEN")), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(delete("/api/assets/" + a), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(get("/api/assets").param("keyword", "NV Tài sản").param("status", "ASSIGNED"), admin))
                .andExpect(status().isOk());
        mvc.perform(as(get("/api/assets").param("userId", String.valueOf(emp)), admin)).andExpect(jsonPath("$.meta.total").value(1));

        // Còn giữ tài sản thì không cho nghỉ việc
        mvc.perform(as(json(put("/api/users/" + emp + "/status"), "{\"status\":\"RESIGNED\",\"date\":\"%s\",\"reason\":\"Thử\"}".formatted(today)), admin))
                .andExpect(status().isBadRequest());

        // Thu hồi: trước ngày cấp bị chặn; hỏng thì tài sản thành BROKEN, không cấp lại được
        mvc.perform(as(json(put("/api/assets/" + a + "/return"), "{\"returnedDate\":\"2025-03-15\",\"condition\":\"GOOD\"}"), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(put("/api/assets/" + a + "/return"), "{\"returnedDate\":\"2025-06-01\",\"condition\":\"BROKEN\",\"note\":\"Vỡ màn hình\"}"), admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.returnCondition").value("BROKEN"));
        mvc.perform(as(get("/api/assets/" + a), admin)).andExpect(jsonPath("$.status").value("BROKEN")).andExpect(jsonPath("$.holder").isEmpty());
        mvc.perform(as(json(put("/api/assets/" + a + "/return"), "{\"returnedDate\":\"2025-06-02\",\"condition\":\"GOOD\"}"), admin))
                .andExpect(status().isBadRequest()); // không đang cấp
        mvc.perform(as(json(post("/api/assets/" + a + "/assign"), "{\"userId\":%d,\"assignedDate\":\"%s\"}".formatted(other, today)), admin))
                .andExpect(status().isBadRequest()); // hỏng

        // Sửa xong: về kho, cấp lại nhưng không trước lần thu hồi gần nhất
        mvc.perform(as(json(put("/api/assets/" + a), asset(code, "AVAILABLE")), admin)).andExpect(jsonPath("$.status").value("AVAILABLE"));
        mvc.perform(as(json(post("/api/assets/" + a + "/assign"), "{\"userId\":%d,\"assignedDate\":\"2025-05-01\"}".formatted(other)), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/assets/" + a + "/assign"), "{\"userId\":%d,\"assignedDate\":\"%s\"}".formatted(other, today)), admin))
                .andExpect(status().isCreated());
        mvc.perform(as(get("/api/assets/" + a + "/history"), admin)).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].employee.id").value(other));
        mvc.perform(as(get("/api/assets/assignments").param("userId", String.valueOf(emp)), admin)).andExpect(jsonPath("$[0].returnedDate").value("2025-06-01"));
        mvc.perform(as(get("/api/assets/summary"), admin)).andExpect(status().isOk()).andExpect(jsonPath("$.categories").isArray());

        // Đã trả hết thì nghỉ việc được
        mvc.perform(as(json(put("/api/users/" + emp + "/status"), "{\"status\":\"RESIGNED\",\"date\":\"%s\",\"reason\":\"Thử\"}".formatted(today)), admin))
                .andExpect(status().isOk());

        // Tài sản đã có lịch sử thì không xóa; tài sản mới thì xóa được
        long b = id(mvc.perform(as(json(post("/api/assets"), asset(unique("TS-"), null)), admin)).andExpect(status().isCreated()).andReturn());
        mvc.perform(as(delete("/api/assets/" + b), admin)).andExpect(status().isNoContent());
    }

    @Test
    void employeeSeesOwnAssetsOnly() throws Exception {
        String user = newUserToken();
        mvc.perform(as(get("/api/me/assets"), user)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(as(get("/api/assets"), user)).andExpect(status().isForbidden());
        mvc.perform(as(json(post("/api/assets"), asset(unique("TS-"), null)), user)).andExpect(status().isForbidden());
    }
}
