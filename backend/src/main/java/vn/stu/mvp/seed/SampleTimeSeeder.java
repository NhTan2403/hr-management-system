package vn.stu.mvp.seed;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.attendance.Attendance;
import vn.stu.mvp.attendance.AttendanceCalc;
import vn.stu.mvp.attendance.AttendanceRepository;
import vn.stu.mvp.attendance.AttendanceService;
import vn.stu.mvp.attendance.Holiday;
import vn.stu.mvp.attendance.HolidayRepository;
import vn.stu.mvp.attendance.Shift;
import vn.stu.mvp.attendance.ShiftRepository;
import vn.stu.mvp.attendance.WorkCalendar;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.leave.LeaveRequest;
import vn.stu.mvp.leave.LeaveRequest.Status;
import vn.stu.mvp.leave.LeaveRequest.Type;
import vn.stu.mvp.leave.LeaveRequestRepository;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Dữ liệu mẫu chấm công và nghỉ phép cho công ty mẫu: ca làm việc, ngày lễ năm nay và năm sau,
 * đơn nghỉ đủ trạng thái, chấm công từ đầu tháng trước tới hôm qua (ngày tính theo lúc khởi tạo).
 * Chỉ thêm một lần (khi chưa có dòng chấm công nào). Hôm nay để trống để bấm thử Vào ca / Ra ca.
 */
@Component
public class SampleTimeSeeder {

    private static final Logger log = LoggerFactory.getLogger(SampleTimeSeeder.class);
    private static final String EMAIL_DOMAIN = "@saomai.vn";

    /** Ngày lễ theo lịch nghỉ năm 2026 (gồm ngày nghỉ bù); năm sau chỉ ghi các ngày dương lịch cố định. */
    private static final String[][] HOLIDAYS = {
            {"2026-01-01", "Tết Dương lịch"},
            {"2026-02-16", "Tết Nguyên đán (29 Tết)"},
            {"2026-02-17", "Tết Nguyên đán (Mùng 1)"},
            {"2026-02-18", "Tết Nguyên đán (Mùng 2)"},
            {"2026-02-19", "Tết Nguyên đán (Mùng 3)"},
            {"2026-02-20", "Tết Nguyên đán (Mùng 4)"},
            {"2026-04-27", "Nghỉ bù Giỗ Tổ Hùng Vương"},
            {"2026-04-30", "Ngày Giải phóng miền Nam"},
            {"2026-05-01", "Ngày Quốc tế Lao động"},
            {"2026-09-01", "Quốc khánh"},
            {"2026-09-02", "Quốc khánh"},
            {"2027-01-01", "Tết Dương lịch"},
            {"2027-04-30", "Ngày Giải phóng miền Nam"},
            {"2027-05-01", "Ngày Quốc tế Lao động"},
            {"2027-09-02", "Quốc khánh"},
    };

    private final ShiftRepository shifts;
    private final HolidayRepository holidays;
    private final AttendanceRepository attendances;
    private final LeaveRequestRepository leaves;
    private final UserRepository users;
    private final WorkCalendar calendar;
    private final DemoScope demo;

    public SampleTimeSeeder(ShiftRepository shifts, HolidayRepository holidays, AttendanceRepository attendances,
                            LeaveRequestRepository leaves, UserRepository users, WorkCalendar calendar, DemoScope demo) {
        this.demo = demo;
        this.shifts = shifts;
        this.holidays = holidays;
        this.attendances = attendances;
        this.leaves = leaves;
        this.users = users;
        this.calendar = calendar;
    }

    @Transactional
    public void seed() {
        Map<String, User> people = demo.people();
        if (people.isEmpty()) return;
        // Chỉ xét chấm công / đơn nghỉ của nhân sự mẫu: có dữ liệu thật vẫn thêm được, chạy lại không thêm trùng
        if (demo.anyOf("Attendance", "user", people.values()) || demo.anyOf("LeaveRequest", "user", people.values())) return;

        // Ngày lễ: chỉ thêm ngày chưa có (không sửa ngày lễ đang có)
        for (String[] h : HOLIDAYS) {
            if (holidays.existsByHolidayDate(LocalDate.parse(h[0]))) continue;
            Holiday holiday = new Holiday();
            holiday.setHolidayDate(LocalDate.parse(h[0]));
            holiday.setName(h[1]);
            holidays.save(holiday);
        }
        Shift office = shifts.findFirstByOrderByIdAsc().orElseThrow();
        Shift early = shift("SOM", "Ca sớm (kinh doanh)", LocalTime.of(7, 0), LocalTime.of(16, 0), 60, 10);
        shift("CHIEU", "Ca chiều", LocalTime.of(13, 0), LocalTime.of(21, 0), 30, 5);
        for (String code : List.of("NV013", "NV014", "NV015", "NV027")) {
            User u = people.get(code);
            if (u != null) u.setShift(early);
        }

        LocalDate today = ContractService.today();
        int leaveCount = seedLeaves(people, today);
        int days = seedAttendance(people, office, today);
        log.info("Đã thêm dữ liệu mẫu chấm công ({} ngày công) và {} đơn nghỉ", days, leaveCount);
    }

    /** Ca mẫu; mã đã có thì dùng ca đang có, không sửa. */
    private Shift shift(String code, String name, LocalTime start, LocalTime end, int breakMin, int grace) {
        var existing = shifts.findAll().stream().filter(x -> x.getCode().equalsIgnoreCase(code)).findFirst();
        if (existing.isPresent()) return existing.get();
        Shift s = new Shift();
        s.setCode(code);
        s.setName(name);
        s.setStartTime(start);
        s.setEndTime(end);
        s.setBreakMinutes(breakMin);
        s.setLateGraceMinutes(grace);
        return shifts.save(s);
    }

    // ---------- Đơn nghỉ ----------

    /** Ngày làm việc thứ n tính từ `from` (n > 0 về sau, n < 0 về trước; không tính from). */
    private LocalDate workday(LocalDate from, int n) {
        LocalDate d = from;
        int step = n > 0 ? 1 : -1;
        for (int left = Math.abs(n); left > 0; ) {
            d = d.plusDays(step);
            if (calendar.isWorkingDay(d)) left--;
        }
        return d;
    }

    /** Ngày làm việc thứ `count` tính từ start (start là ngày làm việc). */
    private LocalDate span(LocalDate start, int count) {
        return count <= 1 ? start : workday(start, count - 1);
    }

    private int seedLeaves(Map<String, User> p, LocalDate today) {
        int year = today.getYear();
        List<LeaveRequest> list = new ArrayList<>();
        // Đơn cũ trong năm (đã duyệt) để quỹ phép có số đã dùng
        list.add(leave(p, "NV007", Type.ANNUAL, LocalDate.of(year, 4, 2), 3, "Về quê dự đám cưới em gái", Status.APPROVED, "NV006", "Đồng ý, chúc gia đình vui vẻ"));
        list.add(leave(p, "NV007", Type.ANNUAL, LocalDate.of(year, 8, 10), 2, "Đưa con đi khám định kỳ", Status.APPROVED, "NV006", null));
        list.add(leave(p, "NV018", Type.ANNUAL, LocalDate.of(year, 6, 15), 5, "Du lịch cùng gia đình", Status.APPROVED, "NV017", "Nhớ bàn giao việc cho Đức"));
        list.add(leave(p, "NV020", Type.ANNUAL, LocalDate.of(year, 9, 14), 2, "Việc gia đình", Status.APPROVED, "NV018", null));
        list.add(leave(p, "NV011", Type.ANNUAL, LocalDate.of(year, 7, 20), 4, "Nghỉ hè cùng gia đình", Status.APPROVED, "NV010", null));
        list.add(leave(p, "NV004", Type.SICK, LocalDate.of(year, 3, 9), 2, "Sốt xuất huyết, có giấy của bệnh viện", Status.APPROVED, "NV002", "Mau khỏe nhé"));
        // Gần đây (rơi vào bảng công tháng trước, tháng này)
        list.add(leave(p, "NV019", Type.ANNUAL, workday(YearMonth.from(today).minusMonths(1).atDay(1), 6), 3, "Về quê có việc gia đình", Status.APPROVED, "NV018", null));
        list.add(leave(p, "NV026", Type.UNPAID, workday(YearMonth.from(today).minusMonths(1).atDay(1), 12), 1, "Thi chứng chỉ IELTS", Status.APPROVED, "NV025", null));
        list.add(leave(p, "NV003", Type.ANNUAL, workday(today, -14), 2, "Nghỉ ngơi sau đợt tuyển dụng", Status.APPROVED, "NV002", null));
        list.add(leave(p, "NV014", Type.ANNUAL, workday(today, -8), 1, "Làm thủ tục giấy tờ nhà đất", Status.APPROVED, "NV013", null));
        list.add(leave(p, "NV011", Type.SICK, workday(today, -4), 1, "Đau dạ dày, đi khám", Status.APPROVED, "NV010", "Giữ gìn sức khỏe"));
        list.add(leave(p, "NV019", Type.ANNUAL, workday(today, 10), 3, "Đi du lịch Đà Lạt", Status.REJECTED, "NV018",
                "Dự án đang vào giai đoạn bàn giao, em sắp xếp sang tháng sau nhé"));
        // Sắp tới: đã duyệt (hiện trên lịch nghỉ) và đang chờ duyệt (để duyệt thử)
        list.add(leave(p, "NV023", Type.ANNUAL, workday(today, 3), 2, "Đưa bố mẹ đi khám sức khỏe", Status.APPROVED, "NV022", null));
        list.add(leave(p, "NV010", Type.ANNUAL, workday(today, 9), 2, "Nghỉ cuối năm cùng gia đình", Status.APPROVED, "NV009", null));
        list.add(leave(p, "NV008", Type.ANNUAL, workday(today, 4), 1, "Làm hồ sơ vay mua nhà ở ngân hàng", Status.PENDING, null, null));
        list.add(leave(p, "NV020", Type.ANNUAL, workday(today, 7), 2, "Về quê dự đám giỗ ông nội", Status.PENDING, null, null));
        list.add(leave(p, "NV026", Type.UNPAID, workday(today, 5), 1, "Phỏng vấn học bổng thạc sĩ", Status.PENDING, null, null));
        list.add(leave(p, "NV012", Type.ANNUAL, workday(today, 6), 1, "Nhận bằng tốt nghiệp", Status.PENDING, null, null));
        list.add(leave(p, "NV005", Type.UNPAID, workday(today, 2), 1, "Thi học kỳ ở trường", Status.PENDING, null, null));
        list.removeIf(java.util.Objects::isNull);
        leaves.saveAll(list);
        return list.size();
    }

    private LeaveRequest leave(Map<String, User> p, String code, Type type, LocalDate start, int workdays, String reason,
                               Status status, String reviewer, String note) {
        User u = p.get(code);
        if (u == null) return null;
        if (!calendar.isWorkingDay(start)) start = workday(start, 1);
        LocalDate end = span(start, workdays);
        LeaveRequest l = new LeaveRequest();
        l.setUser(u);
        l.setType(type);
        l.setStartDate(start);
        l.setEndDate(end);
        l.setWorkingDays(BigDecimal.valueOf(calendar.workingDays(start, end)).setScale(1));
        l.setReason(reason);
        l.setStatus(status);
        if (status != Status.PENDING) {
            l.setReviewedBy(p.get(reviewer));
            l.setReviewNote(note);
            l.setReviewedAt(start.minusDays(3).atTime(9, 30).atZone(AttendanceService.ZONE).toInstant());
        }
        return l;
    }

    // ---------- Chấm công ----------

    private int seedAttendance(Map<String, User> people, Shift office, LocalDate today) {
        LocalDate from = YearMonth.from(today).minusMonths(1).atDay(1);
        LocalDate to = today.minusDays(1);
        if (to.isBefore(from)) return 0;
        Set<LocalDate> off = new TreeSet<>(calendar.holidays(from, to).keySet());
        List<Long> ids = people.values().stream().map(User::getId).toList();
        Map<Long, Set<LocalDate>> onLeave = new HashMap<>();
        for (LeaveRequest l : leaves.findApproved(ids, from, to)) {
            Set<LocalDate> set = onLeave.computeIfAbsent(l.getUser().getId(), k -> new TreeSet<>());
            for (LocalDate d = l.getStartDate(); !d.isAfter(l.getEndDate()); d = d.plusDays(1)) set.add(d);
        }
        List<Attendance> rows = new ArrayList<>();
        for (User u : people.values()) {
            Shift shift = u.getShift() != null ? u.getShift() : office;
            // Người đang tạm nghỉ: chỉ có công tới 3 tuần trước
            LocalDate last = u.getStatus() == EmployeeStatus.ON_LEAVE ? to.minusWeeks(3) : to;
            for (LocalDate d = from; !d.isAfter(last); d = d.plusDays(1)) {
                if (WorkCalendar.isWeekend(d) || off.contains(d)) continue;
                if (u.getStartDate() != null && d.isBefore(u.getStartDate())) continue;
                if (u.getResignDate() != null && d.isAfter(u.getResignDate())) continue;
                if (onLeave.getOrDefault(u.getId(), Set.of()).contains(d)) continue;
                Attendance a = day(u, shift, d);
                if (a != null) rows.add(a);
            }
        }
        attendances.saveAll(rows);
        return rows.size();
    }

    /** Một ngày công ngẫu nhiên nhưng cố định theo (nhân viên, ngày): đa số đúng giờ, một ít trễ, về sớm, quên ra ca, vắng. */
    private Attendance day(User u, Shift shift, LocalDate d) {
        Random r = new Random(u.getEmployeeCode().hashCode() * 31L + d.toEpochDay());
        int roll = r.nextInt(100);
        if (roll < 2) return null; // vắng không phép
        LocalTime start = shift.getStartTime();
        LocalTime end = shift.getEndTime();
        LocalTime in;
        LocalTime out;
        String note = null;
        if (roll < 80) {
            in = start.minusMinutes(20).plusMinutes(r.nextInt(25));
            out = end.plusMinutes(r.nextInt(45));
        } else if (roll < 91) {
            in = start.plusMinutes(shift.getLateGraceMinutes() + 1 + r.nextInt(45));
            out = end.plusMinutes(r.nextInt(30));
        } else if (roll < 95) {
            in = start.minusMinutes(10).plusMinutes(r.nextInt(12));
            out = end.minusMinutes(15 + r.nextInt(60));
        } else if (roll < 97) {
            in = start.plusMinutes(4 * 60 + 50 + r.nextInt(20));
            out = end.plusMinutes(r.nextInt(20));
            note = "Nghỉ buổi sáng việc riêng, đã báo trưởng phòng";
        } else {
            in = start.minusMinutes(15).plusMinutes(r.nextInt(20));
            out = null; // quên bấm ra ca
        }
        Attendance a = new Attendance();
        a.setUser(u);
        a.setWorkDate(d);
        a.setShift(shift);
        a.setCheckIn(at(d, in));
        a.setCheckOut(out == null ? null : at(d, out));
        a.setNote(note);
        AttendanceCalc.Result res = AttendanceCalc.compute(shift, d, a.getCheckIn(), a.getCheckOut(), AttendanceService.ZONE);
        a.setLateMinutes(res.lateMinutes());
        a.setEarlyMinutes(res.earlyMinutes());
        a.setWorkValue(res.workValue());
        return a;
    }

    private static Instant at(LocalDate d, LocalTime t) {
        return d.atTime(t).atZone(AttendanceService.ZONE).toInstant();
    }
}
