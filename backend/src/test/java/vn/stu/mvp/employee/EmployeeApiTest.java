package vn.stu.mvp.employee;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.stu.mvp.ApiTestSupport;

class EmployeeApiTest extends ApiTestSupport {

    private static final String BODY = """
            {"employeeCode":"NV0001","fullName":"Nguyễn Văn A","email":"a.nguyen@example.com",
             "department":"Phòng Kỹ thuật","position":"Developer","hireDate":"2026-11-16"}""";

    @Autowired EmployeeRepository repository;
    String token;

    @BeforeEach
    void setUp() throws Exception {
        repository.deleteAll();
        token = adminToken();
    }

    @Test
    void createListUpdateDelete() throws Exception {
        long id = id(mvc.perform(as(json(post("/api/employees"), BODY), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn());

        mvc.perform(as(get("/api/employees"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.meta.page").value(1))
                .andExpect(jsonPath("$.result[0].employeeCode").value("NV0001"));

        mvc.perform(as(json(put("/api/employees/" + id), BODY.replace("Developer", "Tester")), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value("Tester"));

        mvc.perform(as(delete("/api/employees/" + id), token)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/employees/" + id), token)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsBlankNameAndDuplicateCode() throws Exception {
        mvc.perform(as(json(post("/api/employees"), BODY.replace("Nguyễn Văn A", "")), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.errors.fullName").exists());

        mvc.perform(as(json(post("/api/employees"), BODY), token)).andExpect(status().isCreated());
        mvc.perform(as(json(post("/api/employees"), BODY), token)).andExpect(status().isConflict());
    }

    @Test
    void paginatesAndSearches() throws Exception {
        for (int i = 1; i <= 12; i++) {
            String department = i <= 4 ? "Phòng Nhân sự" : "Phòng Kỹ thuật";
            mvc.perform(as(json(post("/api/employees"), BODY.replace("NV0001", "NV%04d".formatted(i))
                            .replace("Phòng Kỹ thuật", department)), token))
                    .andExpect(status().isCreated());
        }
        mvc.perform(as(get("/api/employees?page=2&size=5"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.page").value(2))
                .andExpect(jsonPath("$.meta.pageSize").value(5))
                .andExpect(jsonPath("$.meta.pages").value(3))
                .andExpect(jsonPath("$.meta.total").value(12))
                .andExpect(jsonPath("$.result.length()").value(5))
                // Mặc định mới nhất trước: trang 2 bắt đầu từ NV0007
                .andExpect(jsonPath("$.result[0].employeeCode").value("NV0007"));

        mvc.perform(as(get("/api/employees?keyword=nhân sự"), token))
                .andExpect(jsonPath("$.meta.total").value(4));
        mvc.perform(as(get("/api/employees?keyword=NV0012"), token))
                .andExpect(jsonPath("$.meta.total").value(1));
        // Ký tự đại diện của LIKE được coi là chữ thường, không khớp tất cả
        mvc.perform(as(get("/api/employees?keyword=%25"), token))
                .andExpect(jsonPath("$.meta.total").value(0));
        mvc.perform(as(get("/api/employees?sort=khongTonTai,asc"), token))
                .andExpect(status().isBadRequest());
    }
}
