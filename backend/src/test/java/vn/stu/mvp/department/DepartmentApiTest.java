package vn.stu.mvp.department;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.stu.mvp.ApiTestSupport;

class DepartmentApiTest extends ApiTestSupport {

    String admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
    }

    long createDept(String code, String name, Long parentId) throws Exception {
        return id(mvc.perform(as(json(post("/api/departments"), """
                        {"code":"%s","name":"%s","parentId":%s}""".formatted(code, name, parentId)), admin))
                .andExpect(status().isCreated()).andReturn());
    }

    @Test
    void crudTreeAndCodeIsUppercaseAndUnique() throws Exception {
        String code = unique("kt");
        long root = createDept(code, "Khối Kỹ thuật", null);
        long child = createDept(unique("PM"), "Phòng Phần mềm", root);
        mvc.perform(as(get("/api/departments/" + root), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(code.toUpperCase()));
        mvc.perform(as(json(post("/api/departments"), """
                        {"code":"%s","name":"Trùng mã"}""".formatted(code.toUpperCase())), admin))
                .andExpect(status().isConflict());
        mvc.perform(as(get("/api/departments/tree"), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + root + ")].children[0].id").value((int) child));
        mvc.perform(as(json(post("/api/departments"), "{\"code\":\"có dấu\",\"name\":\"\"}"), admin))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.code").exists())
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void parentCannotCreateACycle() throws Exception {
        long a = createDept(unique("A"), "Phòng A", null);
        long b = createDept(unique("B"), "Phòng B", a);
        mvc.perform(as(json(put("/api/departments/" + a), """
                        {"code":"%s","name":"Phòng A","parentId":%d}""".formatted(unique("A"), b)), admin))
                .andExpect(status().isBadRequest());
        mvc.perform(as(json(put("/api/departments/" + a), """
                        {"code":"%s","name":"Phòng A","parentId":%d}""".formatted(unique("A"), a)), admin))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cannotDeleteWithChildrenOrEmployees() throws Exception {
        long parent = createDept(unique("P"), "Phòng cha", null);
        long child = createDept(unique("C"), "Phòng con", parent);
        mvc.perform(as(delete("/api/departments/" + parent), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/users"), """
                        {"name":"Nhân viên phòng con","email":"%s","password":"%s","departmentId":%d}"""
                        .formatted(uniqueEmail(), USER_PASSWORD, child)), admin))
                .andExpect(status().isCreated());
        mvc.perform(as(delete("/api/departments/" + child), admin)).andExpect(status().isBadRequest());
        long empty = createDept(unique("E"), "Phòng trống", null);
        mvc.perform(as(delete("/api/departments/" + empty), admin)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/departments/" + empty), admin)).andExpect(status().isNotFound());
    }
}
