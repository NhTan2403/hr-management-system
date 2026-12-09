package vn.stu.mvp.announcement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.stu.mvp.ApiTestSupport;

/** Nội quy / thông báo: nháp, hẹn giờ, công bố, ghim, xác nhận đã đọc, đọc lại khi nội quy đổi nội dung, phân quyền. */
class AnnouncementApiTest extends ApiTestSupport {

    static final DateTimeFormatter F = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    String admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = adminToken();
    }

    static String at(LocalDateTime t) {
        return t == null ? "null" : "\"" + t.format(F) + "\"";
    }

    static LocalDateTime now() {
        return LocalDateTime.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    String body(String title, String category, boolean pinned, LocalDateTime publishedAt, String effectiveDate) {
        return "{\"title\":\"%s\",\"content\":\"Nội dung %s\",\"category\":\"%s\",\"pinned\":%s,\"publishedAt\":%s,\"effectiveDate\":%s}"
                .formatted(title, title, category, pinned, at(publishedAt), effectiveDate == null ? "null" : "\"" + effectiveDate + "\"");
    }

    long create(String body) throws Exception {
        return id(mvc.perform(as(json(post("/api/announcements"), body), admin)).andExpect(status().isCreated()).andReturn());
    }

    @Test
    void draftScheduledPublishedAndReads() throws Exception {
        String tag = unique("TB");
        LocalDateTime past = now().minusHours(1);
        String today = past.toLocalDate().toString();
        long notice = create(body(tag + " thông báo", "NOTICE", false, past, null));
        long rule = create(body(tag + " nội quy", "REGULATION", true, past, today));
        long draft = create(body(tag + " nháp", "NOTICE", false, null, null));
        long scheduled = create(body(tag + " hẹn giờ", "POLICY", false, now().plusDays(3), now().plusDays(10).toLocalDate().toString()));

        // Nội quy / chính sách bắt buộc ngày hiệu lực
        mvc.perform(as(json(post("/api/announcements"), body(tag, "POLICY", false, past, null)), admin)).andExpect(status().isBadRequest());
        mvc.perform(as(json(post("/api/announcements"), "{\"title\":\"\",\"content\":\"x\",\"category\":\"NOTICE\"}"), admin))
                .andExpect(status().isBadRequest());

        mvc.perform(as(get("/api/announcements").param("keyword", tag).param("status", "DRAFT"), admin))
                .andExpect(jsonPath("$.meta.total").value(1)).andExpect(jsonPath("$.result[0].id").value(draft));
        mvc.perform(as(get("/api/announcements/" + scheduled), admin)).andExpect(jsonPath("$.status").value("SCHEDULED"));

        // Nhân viên chỉ thấy bài đã công bố; bài ghim lên đầu
        String user = newUserToken();
        List<Integer> ids = read(mvc.perform(as(get("/api/me/announcements"), user)).andExpect(status().isOk()).andReturn(), "$[*].id");
        assertThat(ids).contains((int) notice, (int) rule).doesNotContain((int) draft, (int) scheduled);
        assertThat(ids.indexOf((int) rule)).isLessThan(ids.indexOf((int) notice));
        mvc.perform(as(get("/api/me/announcements/" + draft), user)).andExpect(status().isNotFound());
        mvc.perform(as(post("/api/me/announcements/" + scheduled + "/read"), user)).andExpect(status().isNotFound());

        // Xác nhận đã đọc (gọi lại không tăng)
        mvc.perform(as(post("/api/me/announcements/" + rule + "/read"), user)).andExpect(status().isNoContent());
        mvc.perform(as(post("/api/me/announcements/" + rule + "/read"), user)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/me/announcements/" + rule), user)).andExpect(jsonPath("$.read").value(true));
        mvc.perform(as(get("/api/announcements/" + rule), admin)).andExpect(jsonPath("$.readCount").value(1));
        mvc.perform(as(get("/api/announcements/" + rule + "/reads"), admin)).andExpect(jsonPath("$.read.length()").value(1));

        // Sửa nội dung nội quy đã công bố: xác nhận cũ bị xóa, mọi người đọc lại
        mvc.perform(as(json(put("/api/announcements/" + rule), body(tag + " nội quy (sửa đổi)", "REGULATION", true, past, today)), admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.readCount").value(0));
        mvc.perform(as(get("/api/me/announcements/" + rule), user)).andExpect(jsonPath("$.read").value(false));
        // Chỉ đổi ghim của thông báo: giữ xác nhận
        mvc.perform(as(post("/api/me/announcements/" + notice + "/read"), user)).andExpect(status().isNoContent());
        mvc.perform(as(json(put("/api/announcements/" + notice), body(tag + " thông báo", "NOTICE", true, past, null)), admin))
                .andExpect(jsonPath("$.readCount").value(1)).andExpect(jsonPath("$.pinned").value(true));

        // Phân quyền
        mvc.perform(as(get("/api/announcements"), user)).andExpect(status().isForbidden());
        mvc.perform(as(json(post("/api/announcements"), body(tag, "NOTICE", false, past, null)), user)).andExpect(status().isForbidden());

        // Xóa bài có lượt đọc
        mvc.perform(as(delete("/api/announcements/" + notice), admin)).andExpect(status().isNoContent());
        mvc.perform(as(get("/api/announcements/" + notice), admin)).andExpect(status().isNotFound());
    }
}
