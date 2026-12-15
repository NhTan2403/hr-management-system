package vn.stu.mvp.user;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.stu.mvp.ApiTestSupport;

/** Hồ sơ nhân sự (M2): đủ trường, lọc, tình trạng, cấp lại mật khẩu, phân quyền gán vai trò, phạm vi trưởng phòng. */
class EmployeeProfileApiTest extends ApiTestSupport {

    String admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
    }

    long roleId(String name) throws Exception {
        List<Number> ids = read(mvc.perform(as(get("/api/roles?keyword=" + name + "&size=50"), admin)).andReturn(),
                "$.result[?(@.name == '" + name + "')].id");
        return ids.get(0).longValue();
    }

    long dept(String name) throws Exception {
        return id(mvc.perform(as(json(post("/api/departments"), """
                        {"code":"%s","name":"%s"}""".formatted(unique("D"), name)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    long employee(String token, String email, String extra) throws Exception {
        return id(mvc.perform(as(json(post("/api/users"), """
                        {"name":"Nguyễn Văn Thử","email":"%s","password":"%s"%s}"""
                        .formatted(email, USER_PASSWORD, extra.isEmpty() ? "" : "," + extra)), token))
                .andExpect(status().isCreated()).andReturn());
    }

    @Test
    void createsFullProfileAndFilters() throws Exception {
        long d = dept("Phòng Hồ sơ");
        String code = unique("NV");
        long id = employee(admin, uniqueEmail(), """
                "employeeCode":"%s","gender":"FEMALE","dateOfBirth":"1995-04-20","phone":"0901 234 567",
                "maritalStatus":"MARRIED","idNumber":"079195001234","departmentId":%d,"employmentType":"FULL_TIME",
                "startDate":"2022-03-01","officialDate":"2022-05-01","baseSalary":18000000,"allowance":1000000,
                "taxCode":"8301234567","socialInsuranceNo":"7901234567\"""".formatted(code, d));
        mvc.perform(as(get("/api/users/" + id), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.employeeCode").value(code.toUpperCase()))
                .andExpect(jsonPath("$.department.id").value((int) d))
                .andExpect(jsonPath("$.baseSalary").value(18000000))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.roles[0].name").value("USER"));
        mvc.perform(as(get("/api/users?departmentId=" + d + "&status=ACTIVE&employmentType=FULL_TIME"), admin))
                .andExpect(jsonPath("$.meta.total").value(1));
        mvc.perform(as(get("/api/users?keyword=" + code), admin))
                .andExpect(jsonPath("$.result[0].id").value((int) id));
        // Mã nhân viên trùng, quản lý là chính mình, quá trẻ
        mvc.perform(as(json(post("/api/users"), """
                        {"name":"Trùng mã","email":"%s","password":"%s","employeeCode":"%s"}"""
                        .formatted(uniqueEmail(), USER_PASSWORD, code)), admin))
                .andExpect(status().isConflict());
        mvc.perform(as(json(put("/api/users/" + id), """
                        {"name":"Nguyễn Văn Thử","managerId":%d}""".formatted(id)), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/users"), """
                        {"name":"Còn nhỏ","email":"%s","password":"%s","dateOfBirth":"2020-01-01"}"""
                        .formatted(uniqueEmail(), USER_PASSWORD)), admin))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resignedEmployeeCannotLogInUntilReactivated() throws Exception {
        String email = uniqueEmail();
        long id = employee(admin, email, "\"startDate\":\"2024-01-01\"");
        mvc.perform(as(json(put("/api/users/" + id + "/status"), "{\"status\":\"RESIGNED\"}"), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(put("/api/users/" + id + "/status"),
                        "{\"status\":\"RESIGNED\",\"date\":\"2026-11-30\",\"reason\":\"Chuyển công tác\"}"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RESIGNED"))
                .andExpect(jsonPath("$.resignReason").value("Chuyển công tác"));
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, USER_PASSWORD)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/directory?keyword=" + email).header("Authorization", "Bearer " + admin))
                .andExpect(jsonPath("$.meta.total").value(0));
        mvc.perform(as(json(put("/api/users/" + id + "/status"), "{\"status\":\"ACTIVE\"}"), admin))
                .andExpect(jsonPath("$.resignDate").doesNotExist());
        login(email, USER_PASSWORD);
    }

    @Test
    void resetPasswordIssuesTemporaryPassword() throws Exception {
        String email = uniqueEmail();
        long id = employee(admin, email, "");
        mvc.perform(as(json(put("/api/users/" + id + "/reset-password"), "{\"password\":\"mat-khau-tam-moi\"}"), admin))
                .andExpect(status().isNoContent());
        mvc.perform(json(post("/api/auth/login"), "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, USER_PASSWORD)))
                .andExpect(status().isUnauthorized());
        String token = read(loginTemp(email, "mat-khau-tam-moi"), "$.accessToken");
        mvc.perform(as(get("/api/auth/me"), token)).andExpect(jsonPath("$.user.mustChangePassword").value(true));
    }

    @Test
    void hrCanOnlyAssignUserOrManagerRoles() throws Exception {
        String hrEmail = uniqueEmail();
        employee(admin, hrEmail, "\"roleIds\":[%d]".formatted(roleId("HR")));
        String hr = read(login(hrEmail, USER_PASSWORD), "$.accessToken");
        mvc.perform(as(json(post("/api/users"), """
                        {"name":"Leo thang","email":"%s","password":"%s","roleIds":[%d]}"""
                        .formatted(uniqueEmail(), USER_PASSWORD, roleId("SUPER_ADMIN"))), hr))
                .andExpect(status().isForbidden());
        employee(hr, uniqueEmail(), "\"roleIds\":[%d]".formatted(roleId("MANAGER")));
        // HR không xóa được tài khoản (chỉ quản trị viên)
        long victim = employee(hr, uniqueEmail(), "");
        mvc.perform(as(delete("/api/users/" + victim), hr)).andExpect(status().isForbidden());
    }

    @Test
    void managerSeesOnlyOwnDepartmentWithoutSalary() throws Exception {
        long d = dept("Phòng Trưởng phòng");
        String mgrEmail = uniqueEmail();
        long mgr = employee(admin, mgrEmail, "\"departmentId\":%d,\"roleIds\":[%d,%d]".formatted(d, roleId("USER"), roleId("MANAGER")));
        mvc.perform(as(json(put("/api/departments/" + d), """
                        {"code":"%s","name":"Phòng Trưởng phòng","managerId":%d}""".formatted(unique("D"), mgr)), admin))
                .andExpect(status().isOk());
        long inside = employee(admin, uniqueEmail(), "\"departmentId\":%d,\"baseSalary\":12000000".formatted(d));
        long outside = employee(admin, uniqueEmail(), "\"baseSalary\":12000000");
        String token = read(login(mgrEmail, USER_PASSWORD), "$.accessToken");
        mvc.perform(as(get("/api/users?size=100"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[*].id", hasItem((int) inside)))
                .andExpect(jsonPath("$.result[*].id", not(hasItem((int) outside))));
        mvc.perform(as(get("/api/users/" + inside), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.baseSalary").doesNotExist());
        mvc.perform(as(get("/api/users/" + outside), token)).andExpect(status().isForbidden());
        mvc.perform(as(json(put("/api/users/" + inside), "{\"name\":\"Không được sửa\"}"), token))
                .andExpect(status().isForbidden());
    }

    @Test
    void profileItemsForHrAndForMe() throws Exception {
        String email = uniqueEmail();
        long id = employee(admin, email, "");
        mvc.perform(as(json(post("/api/users/" + id + "/bank-accounts"), "{\"bankName\":\"\",\"accountNumber\":\"abc\"}"), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.bankName").exists())
                .andExpect(jsonPath("$.errors.accountNumber").exists());
        long bank = id(mvc.perform(as(json(post("/api/users/" + id + "/bank-accounts"),
                        "{\"bankName\":\"Vietcombank\",\"accountNumber\":\"0071000123456\",\"primary\":true}"), admin))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(as(get("/api/users/" + id + "/bank-accounts"), admin))
                .andExpect(jsonPath("$[0].bankName").value("Vietcombank"));
        mvc.perform(as(get("/api/users/" + id + "/khong-co"), admin)).andExpect(status().isNotFound());

        String token = read(login(email, USER_PASSWORD), "$.accessToken");
        mvc.perform(as(json(post("/api/me/dependents"),
                        "{\"fullName\":\"Nguyễn Minh Khôi\",\"relationship\":\"Con\",\"taxDeduction\":true}"), token))
                .andExpect(status().isCreated());
        mvc.perform(as(get("/api/me/profile"), token))
                .andExpect(jsonPath("$.dependentsCount").value(1));
        mvc.perform(as(get("/api/me/bank-accounts"), token)).andExpect(jsonPath("$[0].id").value((int) bank));
        // Không sửa được mục của người khác qua /api/me
        long other = employee(admin, uniqueEmail(), "");
        long otherBank = id(mvc.perform(as(json(post("/api/users/" + other + "/bank-accounts"),
                        "{\"bankName\":\"BIDV\",\"accountNumber\":\"123\"}"), admin)).andReturn());
        mvc.perform(as(delete("/api/me/bank-accounts/" + otherBank), token)).andExpect(status().isNotFound());
        // Nhân viên không gọi được API quản lý hồ sơ
        mvc.perform(as(get("/api/users/" + id + "/bank-accounts"), token)).andExpect(status().isForbidden());
    }
}
