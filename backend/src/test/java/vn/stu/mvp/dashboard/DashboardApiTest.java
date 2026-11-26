package vn.stu.mvp.dashboard;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.employee.EmployeeRepository;

class DashboardApiTest extends ApiTestSupport {

    @Autowired EmployeeRepository employees;

    @Test
    void countsEverythingAndGroupsEmployeesByDepartment() throws Exception {
        employees.deleteAll();
        String token = adminToken();
        String[] departments = {"Phòng A", "Phòng B", "Phòng B"};
        for (int i = 0; i < departments.length; i++) {
            mvc.perform(as(json(post("/api/employees"), """
                            {"employeeCode":"DB%d","fullName":"Nhân viên %d","email":"db%d@example.com","department":"%s"}"""
                            .formatted(i, i, i, departments[i])), token))
                    .andExpect(status().isCreated());
        }
        mvc.perform(as(get("/api/dashboard"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalEmployees").value(3))
                .andExpect(jsonPath("$.totalUsers", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.totalRoles", greaterThanOrEqualTo(3)))
                .andExpect(jsonPath("$.totalPermissions", greaterThanOrEqualTo(26)))
                .andExpect(jsonPath("$.employeesByDepartment[0].name").value("Phòng B"))
                .andExpect(jsonPath("$.employeesByDepartment[0].total").value(2))
                .andExpect(jsonPath("$.employeesByDepartment[1].total").value(1));
        employees.deleteAll();
    }
}
