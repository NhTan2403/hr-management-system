package vn.stu.mvp.file;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import vn.stu.mvp.ApiTestSupport;

class FileApiTest extends ApiTestSupport {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 1, 2, 3};

    private static MockMultipartFile file(String name) {
        return new MockMultipartFile("file", name, "image/png", PNG);
    }

    @Test
    void uploadedImageIsServedBack() throws Exception {
        MvcResult uploaded = mvc.perform(as(multipart("/api/files").file(file("ảnh đại diện.png"))
                        .param("folder", "avatars"), newUserToken()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.folder").value("avatars"))
                .andExpect(jsonPath("$.size").value(PNG.length))
                .andReturn();
        String url = read(uploaded, "$.fileUrl");
        org.junit.jupiter.api.Assertions.assertTrue(url.matches("/uploads/avatars/\\d+_[A-Za-z0-9._-]+\\.png"), url);

        // Ảnh xem được mà không cần token (thẻ <img> không gửi header Authorization)
        mvc.perform(get(url)).andExpect(status().isOk()).andExpect(content().bytes(PNG));
    }

    @Test
    void rejectsBadUploads() throws Exception {
        String token = adminToken();
        mvc.perform(multipart("/api/files").file(file("a.png")).param("folder", "avatars"))
                .andExpect(status().isUnauthorized());
        mvc.perform(as(multipart("/api/files").file(file("a.png")).param("folder", "../etc"), token))
                .andExpect(status().isBadRequest());
        mvc.perform(as(multipart("/api/files").file(file("ma-doc.html")).param("folder", "logos"), token))
                .andExpect(status().isBadRequest());
        mvc.perform(as(multipart("/api/files").file(file("anh.png.exe")).param("folder", "logos"), token))
                .andExpect(status().isBadRequest());
        mvc.perform(as(multipart("/api/files").param("folder", "logos"), token))
                .andExpect(status().isBadRequest());
        mvc.perform(as(multipart("/api/files")
                        .file(new MockMultipartFile("file", "to.png", "image/png", new byte[5 * 1024 * 1024 + 1]))
                        .param("folder", "logos"), token))
                .andExpect(status().isBadRequest());
    }
}
