package vn.stu.mvp.department;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.stu.mvp.ApiTestSupport;

/** Công ty – phòng ban – vị trí – trưởng phòng phải khớp nhau (DESIGN_V3 mục 5a). */
class OrganizationConsistencyApiTest extends ApiTestSupport {

    String admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
    }

    long company(String name) throws Exception {
        return id(mvc.perform(as(json(post("/api/companies"), "{\"name\":\"%s\"}".formatted(name)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    long dept(String name, Long companyId, Long parentId) throws Exception {
        return id(mvc.perform(as(json(post("/api/departments"), """
                        {"code":"%s","name":"%s","companyId":%s,"parentId":%s}""".formatted(unique("D"), name, companyId, parentId)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    long employee(String extra) throws Exception {
        return id(mvc.perform(as(json(post("/api/users"), """
                        {"name":"Nhân viên","email":"%s","password":"%s",%s}""".formatted(uniqueEmail(), USER_PASSWORD, extra)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    @Test
    void companyFollowsTheDepartment() throws Exception {
        long c1 = company("Công ty Một");
        long c2 = company("Công ty Hai");
        String code = unique("D");
        long d = id(mvc.perform(as(json(post("/api/departments"), """
                        {"code":"%s","name":"Phòng theo công ty","companyId":%d}""".formatted(code, c1)), admin)).andReturn());
        // Gửi công ty khác vẫn bị lấy theo công ty của phòng ban
        long u = employee("\"departmentId\":%d,\"companyId\":%d".formatted(d, c2));
        mvc.perform(as(get("/api/users/" + u), admin)).andExpect(jsonPath("$.company.id").value((int) c1));
        // Đổi công ty của phòng thì nhân viên của phòng đổi theo
        mvc.perform(as(json(put("/api/departments/" + d), """
                        {"code":"%s","name":"Phòng theo công ty","companyId":%d}""".formatted(code, c2)), admin))
                .andExpect(status().isOk());
        mvc.perform(as(get("/api/users/" + u), admin)).andExpect(jsonPath("$.company.id").value((int) c2));
        // Không có phòng ban thì chọn công ty trực tiếp
        long free = employee("\"companyId\":%d".formatted(c1));
        mvc.perform(as(get("/api/users/" + free), admin)).andExpect(jsonPath("$.company.id").value((int) c1));
    }

    @Test
    void departmentPositionOnlyForThatDepartment() throws Exception {
        long d = dept("Phòng Kỹ thuật", null, null);
        long child = dept("Nhóm Web", null, d);
        long other = dept("Phòng Khác", null, null);
        long position = id(mvc.perform(as(json(post("/api/positions"), """
                        {"code":"%s","name":"Kỹ sư phần mềm","departmentId":%d}""".formatted(unique("KS"), d)), admin))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(as(json(post("/api/users"), """
                        {"name":"Sai phòng","email":"%s","password":"%s","departmentId":%d,"positionId":%d}"""
                        .formatted(uniqueEmail(), USER_PASSWORD, other, position)), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/users"), """
                        {"name":"Chưa có phòng","email":"%s","password":"%s","positionId":%d}"""
                        .formatted(uniqueEmail(), USER_PASSWORD, position)), admin))
                .andExpect(status().isBadRequest());
        employee("\"departmentId\":%d,\"positionId\":%d".formatted(d, position));
        employee("\"departmentId\":%d,\"positionId\":%d".formatted(child, position));
    }

    @Test
    void managerMustBelongToTheDepartmentAndStayThere() throws Exception {
        String code = unique("D");
        long outsider = employee("\"startDate\":\"2024-01-01\"");
        // Phòng mới chưa có ai nên chưa gán trưởng phòng được
        mvc.perform(as(json(post("/api/departments"), """
                        {"code":"%s","name":"Phòng mới","managerId":%d}""".formatted(code, outsider)), admin))
                .andExpect(status().isBadRequest());
        long d = id(mvc.perform(as(json(post("/api/departments"), """
                        {"code":"%s","name":"Phòng mới"}""".formatted(code)), admin)).andReturn());
        mvc.perform(as(json(put("/api/departments/" + d), """
                        {"code":"%s","name":"Phòng mới","managerId":%d}""".formatted(code, outsider)), admin))
                .andExpect(status().isBadRequest());
        long member = employee("\"departmentId\":%d,\"startDate\":\"2024-01-01\"".formatted(d));
        mvc.perform(as(json(put("/api/departments/" + d), """
                        {"code":"%s","name":"Phòng mới","managerId":%d}""".formatted(code, member)), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.manager.id").value((int) member));
        // Đang là trưởng phòng: không chuyển phòng, không cho nghỉ việc được
        long other = dept("Phòng khác", null, null);
        mvc.perform(as(json(put("/api/users/" + member), """
                        {"name":"Nhân viên","departmentId":%d}""".formatted(other)), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(put("/api/users/" + member + "/status"),
                        "{\"status\":\"RESIGNED\",\"date\":\"2026-12-01\",\"reason\":\"Nghỉ\"}"), admin))
                .andExpect(status().isBadRequest());
        // Sửa hồ sơ mà vẫn giữ phòng thì được
        mvc.perform(as(json(put("/api/users/" + member), """
                        {"name":"Trưởng phòng mới","departmentId":%d}""".formatted(d)), admin))
                .andExpect(status().isOk());
    }
}
