package vn.stu.mvp.dashboard;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import vn.stu.mvp.ApiTestSupport;

class DashboardApiTest extends ApiTestSupport {

    @Test
    void countsEmployeesByDepartment() throws Exception {
        String token = adminToken();
        long deptId = id(mvc.perform(as(json(post("/api/departments"),
                        "{\"code\":\"%s\",\"name\":\"Phòng Thống kê\"}".formatted(unique("TK"))), token))
                .andExpect(status().isCreated()).andReturn());
        for (int i = 0; i < 3; i++) {
            mvc.perform(as(json(post("/api/users"), """
                            {"name":"Nhân viên %d","email":"%s","password":"%s","departmentId":%d}"""
                            .formatted(i, uniqueEmail(), USER_PASSWORD, deptId)), token))
                    .andExpect(status().isCreated());
        }
        mvc.perform(as(get("/api/dashboard"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEmployees", greaterThanOrEqualTo(4)))
                .andExpect(jsonPath("$.totalDepartments", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.totalPermissions", greaterThanOrEqualTo(40)))
                .andExpect(jsonPath("$.employeesByDepartment[?(@.id == " + deptId + ")].total").value(3));
    }
}
