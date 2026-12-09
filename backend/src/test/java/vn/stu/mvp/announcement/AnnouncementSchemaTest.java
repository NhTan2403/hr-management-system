package vn.stu.mvp.announcement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import vn.stu.mvp.ApiTestSupport;
import vn.stu.mvp.user.UserRepository;

/** Bảng announcements, announcement_reads (V11) khớp entity; đếm người đọc; xóa tài khoản xóa lượt đọc, giữ bài đăng. */
class AnnouncementSchemaTest extends ApiTestSupport {

    @Autowired
    AnnouncementRepository announcements;
    @Autowired
    AnnouncementReadRepository reads;
    @Autowired
    UserRepository users;

    @Test
    void countsReadsAndKeepsPostWhenAuthorDeleted() throws Exception {
        long author = id(createUser(uniqueEmail()));
        long reader = id(createUser(uniqueEmail()));
        Announcement a = new Announcement();
        a.setTitle("Nội quy lao động");
        a.setContent("Nội dung");
        a.setCategory(AnnouncementCategory.REGULATION);
        a.setPinned(true);
        a.setPublishedAt(LocalDateTime.now().minusHours(1));
        a.setCreatedBy(users.getReferenceById(author));
        a = announcements.saveAndFlush(a);
        assertThat(a.isPublishedAt(LocalDateTime.now())).isTrue();
        reads.saveAndFlush(new AnnouncementRead(a, users.getReferenceById(reader), LocalDateTime.now()));
        reads.saveAndFlush(new AnnouncementRead(a, users.getReferenceById(author), LocalDateTime.now()));

        List<Object[]> counts = reads.countByAnnouncement(List.of(a.getId()));
        assertThat(((Number) counts.get(0)[1]).longValue()).isEqualTo(2);
        assertThat(reads.readIds(reader, List.of(a.getId()))).containsExactly(a.getId());

        mvc.perform(as(delete("/api/users/" + reader), adminToken())).andExpect(status().isNoContent());
        mvc.perform(as(delete("/api/users/" + author), adminToken())).andExpect(status().isNoContent());
        assertThat(reads.findByAnnouncementIdOrderByReadAtDesc(a.getId())).isEmpty();
        assertThat(announcements.findById(a.getId())).isPresent();
    }
}
