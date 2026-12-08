package vn.stu.mvp.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.role.RoleRepository;

class UserApiTest extends ApiTestSupport {

    @Autowired RoleRepository roles;
    @Autowired UserRepository users;
    String token;

    @BeforeEach
    void setUp() throws Exception {
        token = adminToken();
    }

    private long roleId(String name) {
        return roles.findByName(name).orElseThrow().getId();
    }

    private long createCompany(String name) throws Exception {
        return id(mvc.perform(as(json(post("/api/companies"), "{\"name\":\"%s\"}".formatted(name)), token))
                .andExpect(status().isCreated()).andReturn());
    }

    @Test
    void createReadUpdateDelete() throws Exception {
        long companyId = createCompany("Công ty A");
        String email = uniqueEmail();
        MvcResult created = mvc.perform(as(json(post("/api/users"), """
                        {"name":"Trần Thị B","email":"%s","password":"%s","age":30,"gender":"FEMALE",
                         "address":"Hà Nội","companyId":%d,"roleIds":[%d]}"""
                        .formatted(email.toUpperCase(), USER_PASSWORD, companyId, roleId("HR"))), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.company.name").value("Công ty A"))
                .andExpect(jsonPath("$.roles[0].name").value("HR"))
                .andReturn();
        long id = id(created);

        // Mật khẩu lưu dạng băm và tài khoản mới đăng nhập được
        org.junit.jupiter.api.Assertions.assertTrue(users.findById(id).orElseThrow().getPassword().startsWith("$2"));
        login(email, USER_PASSWORD);

        mvc.perform(as(json(put("/api/users/" + id),
                        "{\"name\":\"Trần Thị B (mới)\",\"age\":31,\"gender\":\"FEMALE\",\"roleIds\":[%d]}"
                                .formatted(roleId("USER"))), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Trần Thị B (mới)"))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.company").doesNotExist())
                .andExpect(jsonPath("$.roles[0].name").value("USER"));

        // Không gửi roleIds thì giữ nguyên vai trò; gửi danh sách rỗng thì gỡ hết
        mvc.perform(as(json(put("/api/users/" + id), "{\"name\":\"Trần Thị B (mới)\"}"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.roles[0].name").value("USER"));
        mvc.perform(as(json(put("/api/users/" + id), "{\"name\":\"Trần Thị B (mới)\",\"roleIds\":[]}"), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles.length()").value(0));

        mvc.perform(as(get("/api/users?keyword=" + email), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1));

        mvc.perform(as(delete("/api/users/" + id), token)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/users/" + id), token)).andExpect(status().isNotFound());
    }

    @Test
    void cannotSortBySensitiveFields() throws Exception {
        mvc.perform(as(get("/api/users?sort=password,asc"), token)).andExpect(status().isBadRequest());
        mvc.perform(as(get("/api/users?sort=name,asc"), token)).andExpect(status().isOk());
    }

    @Test
    void validatesAndReportsConflictsAndMissingReferences() throws Exception {
        mvc.perform(as(json(post("/api/users"), "{\"name\":\"\",\"email\":\"sai\",\"password\":\"ngan\"}"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists());
        mvc.perform(as(json(post("/api/users"),
                        "{\"name\":\"Trùng\",\"email\":\"%s\",\"password\":\"%s\"}".formatted(ADMIN_EMAIL, USER_PASSWORD)), token))
                .andExpect(status().isConflict());
        mvc.perform(as(json(post("/api/users"),
                        "{\"name\":\"X\",\"email\":\"%s\",\"password\":\"%s\",\"companyId\":999999}"
                                .formatted(uniqueEmail(), USER_PASSWORD)), token))
                .andExpect(status().isNotFound());
        mvc.perform(as(json(post("/api/users"),
                        "{\"name\":\"X\",\"email\":\"%s\",\"password\":\"%s\",\"roleIds\":[999999]}"
                                .formatted(uniqueEmail(), USER_PASSWORD)), token))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminCannotDeleteOrDemoteThemself() throws Exception {
        long adminId = users.findByEmail(ADMIN_EMAIL).orElseThrow().getId();
        mvc.perform(as(delete("/api/users/" + adminId), token)).andExpect(status().isBadRequest());
        mvc.perform(as(json(put("/api/users/" + adminId), "{\"name\":\"Quản trị viên\",\"roleIds\":[]}"), token))
                .andExpect(status().isBadRequest());
        mvc.perform(as(get("/api/auth/me"), token)).andExpect(jsonPath("$.superAdmin").value(true));
    }

    @Test
    void filtersByCompanyAndDeletingCompanyKeepsUsers() throws Exception {
        long companyId = createCompany("Công ty sắp xóa");
        long userId = id(mvc.perform(as(json(post("/api/users"),
                        "{\"name\":\"Nhân viên C\",\"email\":\"%s\",\"password\":\"%s\",\"companyId\":%d}"
                                .formatted(uniqueEmail(), USER_PASSWORD, companyId)), token))
                .andExpect(status().isCreated()).andReturn());

        mvc.perform(as(get("/api/users?companyId=" + companyId), token))
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.result[0].id").value(userId));

        mvc.perform(as(delete("/api/companies/" + companyId), token)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/users/" + userId), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company").doesNotExist());
    }
}
