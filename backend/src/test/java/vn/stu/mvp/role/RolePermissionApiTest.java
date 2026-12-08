package vn.stu.mvp.role;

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
import vn.stu.mvp.user.UserRepository;

class RolePermissionApiTest extends ApiTestSupport {

    @Autowired RoleRepository roles;
    @Autowired UserRepository users;
    String admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
    }

    private long createPermission(String path, String method) throws Exception {
        return id(mvc.perform(as(json(post("/api/permissions"),
                        "{\"name\":\"Quyền thử\",\"apiPath\":\"%s\",\"method\":\"%s\",\"module\":\"test\"}"
                                .formatted(path, method)), admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.module").value("TEST"))
                .andReturn());
    }

    @Test
    void seededCatalogueIsListed() throws Exception {
        mvc.perform(as(get("/api/permissions?keyword=/api/departments&size=50"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(5));
        mvc.perform(as(get("/api/permissions?keyword=/api/employees&size=50"), admin))
                .andExpect(jsonPath("$.meta.total").value(0));
        mvc.perform(as(get("/api/roles?keyword=MANAGER"), admin))
                .andExpect(jsonPath("$.result[0].name").value("MANAGER"));
        mvc.perform(as(get("/api/roles?keyword=HR"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[0].name").value("HR"))
                .andExpect(jsonPath("$.result[0].permissions").isNotEmpty());
    }

    @Test
    void permissionValidationAndUniqueness() throws Exception {
        String path = "/api/" + unique("thu");
        long id = createPermission(path, "GET");
        mvc.perform(as(json(post("/api/permissions"),
                        "{\"name\":\"Trùng\",\"apiPath\":\"%s\",\"method\":\"GET\",\"module\":\"TEST\"}".formatted(path)), admin))
                .andExpect(status().isConflict());
        mvc.perform(as(json(post("/api/permissions"),
                        "{\"name\":\"Sai\",\"apiPath\":\"khong-co-gach\",\"method\":\"FETCH\",\"module\":\"TEST\"}"), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.apiPath").exists())
                .andExpect(jsonPath("$.errors.method").exists());
        mvc.perform(as(json(put("/api/permissions/" + id),
                        "{\"name\":\"Đổi tên\",\"apiPath\":\"%s\",\"method\":\"GET\",\"module\":\"TEST\"}".formatted(path)), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Đổi tên"));
        mvc.perform(as(delete("/api/permissions/" + id), admin)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/permissions/" + id), admin)).andExpect(status().isNotFound());
    }

    /** Luồng chính của phân quyền động: cấp quyền qua vai trò là dùng được ngay, gỡ là mất ngay. */
    @Test
    void grantingAndRevokingTakesEffectImmediately() throws Exception {
        String email = uniqueEmail();
        long userId = id(createUser(email));
        String userToken = read(login(email, USER_PASSWORD), "$.accessToken");
        mvc.perform(as(json(post("/api/companies"), "{\"name\":\"Chưa có quyền\"}"), userToken))
                .andExpect(status().isForbidden());

        java.util.List<Number> ids = read(mvc.perform(
                as(get("/api/permissions?keyword=/api/companies&size=50"), admin)).andReturn(),
                "$.result[?(@.method=='POST')].id");
        long createCompany = ids.get(0).longValue();
        String roleName = unique("EDITOR_");
        MvcResult role = mvc.perform(as(json(post("/api/roles"),
                        "{\"name\":\"%s\",\"description\":\"Được tạo công ty\",\"permissionIds\":[%d]}"
                                .formatted(roleName.toLowerCase(), createCompany)), admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(roleName))
                .andExpect(jsonPath("$.permissions[0].apiPath").value("/api/companies"))
                .andReturn();
        long roleId = id(role);

        mvc.perform(as(json(put("/api/users/" + userId),
                        "{\"name\":\"Người Dùng Thử\",\"roleIds\":[%d]}".formatted(roleId)), admin))
                .andExpect(status().isOk());

        // Cùng access token cũ, không cần đăng nhập lại
        mvc.perform(as(json(post("/api/companies"), "{\"name\":\"Đã có quyền\"}"), userToken))
                .andExpect(status().isCreated());
        mvc.perform(as(get("/api/companies"), userToken)).andExpect(status().isForbidden());

        // Xóa quyền: vai trò mất quyền đó, người dùng bị chặn lại
        mvc.perform(as(json(put("/api/roles/" + roleId),
                        "{\"name\":\"%s\",\"permissionIds\":[]}".formatted(roleName)), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions").isEmpty());
        mvc.perform(as(json(post("/api/companies"), "{\"name\":\"Hết quyền\"}"), userToken))
                .andExpect(status().isForbidden());

        // Xóa vai trò đang gán cho người dùng: người dùng vẫn còn, chỉ mất vai trò
        mvc.perform(as(delete("/api/roles/" + roleId), admin)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/users/" + userId), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles").isEmpty());
    }

    @Test
    void deletingAPermissionRemovesItFromRoles() throws Exception {
        long permissionId = createPermission("/api/" + unique("tam"), "DELETE");
        long roleId = id(mvc.perform(as(json(post("/api/roles"),
                        "{\"name\":\"%s\",\"permissionIds\":[%d]}".formatted(unique("TMP_"), permissionId)), admin))
                .andExpect(status().isCreated()).andReturn());
        mvc.perform(as(delete("/api/permissions/" + permissionId), admin)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/roles/" + roleId), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.permissions").isEmpty());
    }

    @Test
    void roleRulesAreEnforced() throws Exception {
        long superAdminId = roles.findByName(Role.SUPER_ADMIN).orElseThrow().getId();
        mvc.perform(as(delete("/api/roles/" + superAdminId), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(json(put("/api/roles/" + superAdminId), "{\"name\":\"KHAC\"}"), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/roles"), "{\"name\":\"HR\"}"), admin)).andExpect(status().isConflict());
        mvc.perform(as(json(post("/api/roles"), "{\"name\":\"có dấu cách\"}"), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/roles"), "{\"name\":\"%s\",\"permissionIds\":[999999]}".formatted(unique("X_"))), admin))
                .andExpect(status().isNotFound());
    }
}
