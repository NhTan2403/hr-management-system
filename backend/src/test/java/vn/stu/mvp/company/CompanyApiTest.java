package vn.stu.mvp.company;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import vn.stu.mvp.ApiTestSupport;

class CompanyApiTest extends ApiTestSupport {

    @Test
    void createReadUpdateDelete() throws Exception {
        String token = adminToken();
        String name = unique("Công ty Kiểm Thử ");
        long id = id(mvc.perform(as(json(post("/api/companies"),
                        "{\"name\":\"%s\",\"description\":\"Mô tả\",\"address\":\"TP. Hồ Chí Minh\"}".formatted(name)), token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdAt").exists())
                .andReturn());

        mvc.perform(as(get("/api/companies?keyword=" + name), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.result[0].address").value("TP. Hồ Chí Minh"));

        mvc.perform(as(json(put("/api/companies/" + id), "{\"name\":\"%s\",\"address\":\"  \"}".formatted(name)), token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.address").doesNotExist())
                .andExpect(jsonPath("$.description").doesNotExist());

        mvc.perform(as(json(put("/api/companies/" + id), "{\"name\":\" \"}"), token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());

        mvc.perform(as(delete("/api/companies/" + id), token)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/companies/" + id), token)).andExpect(status().isNotFound());
        mvc.perform(as(delete("/api/companies/" + id), token)).andExpect(status().isNotFound());
    }
}
