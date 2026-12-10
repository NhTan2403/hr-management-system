package vn.stu.mvp.seed;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.announcement.Announcement;
import vn.stu.mvp.announcement.AnnouncementCategory;
import vn.stu.mvp.announcement.AnnouncementRead;
import vn.stu.mvp.announcement.AnnouncementReadRepository;
import vn.stu.mvp.announcement.AnnouncementRepository;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Nội quy / thông báo mẫu: nội quy lao động (ghim, một số người đã xác nhận đọc), chính sách công tác phí,
 * thông báo nghỉ Tết Dương lịch, thông báo khám sức khỏe hẹn giờ, một bản nháp. Chỉ thêm khi bảng còn trống.
 */
@Component
public class SampleAnnouncementSeeder {

    private static final Logger log = LoggerFactory.getLogger(SampleAnnouncementSeeder.class);

    private final AnnouncementRepository announcements;
    private final AnnouncementReadRepository reads;
    private final UserRepository users;

    public SampleAnnouncementSeeder(AnnouncementRepository announcements, AnnouncementReadRepository reads, UserRepository users) {
        this.announcements = announcements;
        this.reads = reads;
        this.users = users;
    }

    @Transactional
    public void seed() {
        Map<String, User> p = new HashMap<>();
        users.findAll().stream().filter(u -> u.getEmail().endsWith("@saomai.vn") && u.getEmployeeCode() != null)
                .forEach(u -> p.put(u.getEmployeeCode(), u));
        if (p.isEmpty()) return;
        // Chỉ xét bài do nhân sự mẫu đăng: có bài thật vẫn thêm được, chạy lại không thêm trùng
        java.util.Set<Long> ids = new java.util.HashSet<>();
        p.values().forEach(u -> ids.add(u.getId()));
        if (announcements.findAll().stream().anyMatch(a -> a.getCreatedBy() != null && ids.contains(a.getCreatedBy().getId()))) return;
        User hr = p.get("NV002");
        LocalDateTime now = LocalDateTime.now(ContractService.ZONE).withSecond(0).withNano(0);
        LocalDate today = now.toLocalDate();
        int nextYear = today.getYear() + 1;

        Announcement rule = add(hr, AnnouncementCategory.REGULATION, true, now.minusDays(20), today.minusDays(5),
                "Nội quy lao động",
                """
                Chương I. Thời giờ làm việc, thời giờ nghỉ ngơi
                Điều 1. Làm việc từ thứ Hai đến thứ Sáu, sáng 08:00 – 12:00, chiều 13:00 – 17:00 (8 giờ mỗi ngày, 40 giờ mỗi tuần).
                Điều 2. Nghỉ giữa giờ 60 phút. Làm thêm giờ phải có sự đồng ý của người lao động và không quá giới hạn của Bộ luật Lao động.
                Điều 3. Nghỉ lễ, Tết, nghỉ hằng năm và nghỉ việc riêng theo Bộ luật Lao động; xin nghỉ trên hệ thống trước ít nhất 1 ngày làm việc (trừ trường hợp ốm đau, khẩn cấp).

                Chương II. Trật tự tại nơi làm việc
                Điều 4. Chấm công vào / ra ca trên hệ thống mỗi ngày làm việc. Đến sau giờ vào ca được ghi nhận là đi trễ.
                Điều 5. Giữ gìn tài sản được cấp phát; làm mất, hỏng do lỗi của mình thì bồi thường theo quy định.

                Chương III. Xử lý kỷ luật lao động
                Điều 6. Hình thức kỷ luật: khiển trách, kéo dài thời hạn nâng lương không quá 6 tháng, cách chức, sa thải. Không phạt tiền, không cắt lương thay việc xử lý kỷ luật.
                """);
        add(hr, AnnouncementCategory.POLICY, false, now.minusDays(12), today.minusDays(12),
                "Chính sách công tác phí",
                """
                1. Áp dụng cho nhân viên được cử đi công tác ngoài thành phố nơi làm việc.
                2. Phụ cấp lưu trú: 200.000 đồng mỗi ngày; tiền phòng thanh toán theo hóa đơn, tối đa 700.000 đồng mỗi đêm.
                3. Đi lại: vé tàu, xe, máy bay hạng phổ thông theo hóa đơn.
                4. Nộp chứng từ cho Phòng Tài chính – Kế toán trong 5 ngày làm việc sau khi về.
                """);
        Announcement tet = add(hr, AnnouncementCategory.NOTICE, false, now.minusDays(2), null,
                "Lịch nghỉ Tết Dương lịch " + nextYear,
                "Toàn công ty nghỉ Tết Dương lịch ngày 01/01/" + nextYear + " (hưởng nguyên lương). "
                        + "Các bộ phận sắp xếp người trực nếu có việc gấp và báo về Phòng Hành chính – Nhân sự.");
        add(hr, AnnouncementCategory.NOTICE, false, now.plusDays(3).withHour(8).withMinute(0), null,
                "Khám sức khỏe định kỳ năm " + today.getYear(),
                "Công ty tổ chức khám sức khỏe định kỳ cho toàn bộ nhân viên. Mỗi phòng đăng ký khung giờ với Phòng Hành chính – Nhân sự; "
                        + "nhân viên nhịn ăn sáng trước khi lấy máu xét nghiệm.");
        add(hr, AnnouncementCategory.NOTICE, false, null, null,
                "Tiệc tất niên cuối năm (bản nháp)",
                "Dự kiến tổ chức tiệc tất niên vào chiều thứ Sáu tuần cuối cùng của năm. Địa điểm và chương trình sẽ thông báo sau.");

        List<String> readRule = List.of("NV001", "NV002", "NV003", "NV005", "NV006", "NV008", "NV010", "NV012", "NV014", "NV019");
        readRule.forEach(code -> read(rule, p.get(code), now.minusDays(18)));
        List.of("NV002", "NV004", "NV007").forEach(code -> read(tet, p.get(code), now.minusDays(1)));
        log.info("Đã thêm 5 bài nội quy / thông báo mẫu");
    }

    private Announcement add(User by, AnnouncementCategory category, boolean pinned, LocalDateTime publishedAt,
                             LocalDate effectiveDate, String title, String content) {
        Announcement a = new Announcement();
        a.setCreatedBy(by);
        a.setCategory(category);
        a.setPinned(pinned);
        a.setPublishedAt(publishedAt);
        a.setEffectiveDate(effectiveDate);
        a.setTitle(title);
        a.setContent(content.strip());
        return announcements.save(a);
    }

    private void read(Announcement a, User u, LocalDateTime at) {
        if (u != null) reads.save(new AnnouncementRead(a, u, at));
    }
}
