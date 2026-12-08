package vn.stu.mvp.position;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.stu.mvp.ApiTestSupport;

class PositionApiTest extends ApiTestSupport {

    String admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
    }

    @Test
    void salaryRangeIsValidatedAndEnforcedOnProfiles() throws Exception {
        mvc.perform(as(json(post("/api/positions"), """
                        {"code":"%s","name":"Sai khung","minSalary":20000000,"maxSalary":10000000}""".formatted(unique("X"))), admin))
                .andExpect(status().isBadRequest());
        long position = id(mvc.perform(as(json(post("/api/positions"), """
                        {"code":"%s","name":"Lập trình viên","minSalary":12000000,"maxSalary":30000000}""".formatted(unique("LTV"))), admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.minSalary").value(12000000))
                .andReturn());
        // Lương ngoài khung của vị trí bị từ chối
        mvc.perform(as(json(post("/api/users"), """
                        {"name":"Ngoài khung","email":"%s","password":"%s","positionId":%d,"baseSalary":5000000}"""
                        .formatted(uniqueEmail(), USER_PASSWORD, position)), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/users"), """
                        {"name":"Trong khung","email":"%s","password":"%s","positionId":%d,"baseSalary":15000000}"""
                        .formatted(uniqueEmail(), USER_PASSWORD, position)), admin))
                .andExpect(status().isCreated());
        mvc.perform(as(get("/api/positions/" + position), admin))
                .andExpect(jsonPath("$.employeeCount").value(1));
        // Vị trí đang có người giữ thì không xóa được
        mvc.perform(as(delete("/api/positions/" + position), admin)).andExpect(status().isBadRequest());
    }
}
