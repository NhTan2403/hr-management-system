package vn.stu.mvp.attendance;

import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.attendance.AttendanceDtos.CreateRequest;
import vn.stu.mvp.attendance.AttendanceDtos.DayRecord;
import vn.stu.mvp.attendance.AttendanceDtos.Employee;
import vn.stu.mvp.attendance.AttendanceDtos.MyMonth;
import vn.stu.mvp.attendance.AttendanceDtos.Row;
import vn.stu.mvp.attendance.AttendanceDtos.Timesheet;
import vn.stu.mvp.attendance.AttendanceDtos.Today;
import vn.stu.mvp.attendance.AttendanceDtos.Totals;
import vn.stu.mvp.attendance.AttendanceDtos.UpdateRequest;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.ConflictException;
import vn.stu.mvp.common.ForbiddenException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.common.XlsxWriter;
import vn.stu.mvp.department.DepartmentService;
import vn.stu.mvp.leave.LeaveRequest;
import vn.stu.mvp.leave.LeaveRequestRepository;
import vn.stu.mvp.security.DataScope;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Chấm công (DESIGN_V3 – M5): nhân viên bấm Vào ca / Ra ca trên web, mỗi người mỗi ngày một dòng.
 * Bảng công tháng cho Phòng nhân sự (toàn bộ) và Trưởng phòng (phòng mình). Phòng nhân sự sửa công kèm lý do.
 * Chỉ chấm công ngày làm việc (thứ Hai – thứ Sáu, không phải ngày lễ).
 */
@Service
public class AttendanceService {

    public static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(1);
    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter VN_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String SELF_EDIT = "Không tự sửa công của chính mình; hãy nhờ người khác trong Phòng nhân sự";

    public record Filter(YearMonth month, String keyword, Long departmentId) {
    }

    private final AttendanceRepository repository;
    private final ShiftRepository shifts;
    private final WorkCalendar calendar;
    private final UserRepository users;
    private final LeaveRequestRepository leaves;
    private final DataScope scope;
    private final DepartmentService departments;
    private Clock clock = Clock.system(ZONE);

    public AttendanceService(AttendanceRepository repository, ShiftRepository shifts, WorkCalendar calendar,
                             UserRepository users, LeaveRequestRepository leaves, DataScope scope,
                             DepartmentService departments) {
        this.repository = repository;
        this.shifts = shifts;
        this.calendar = calendar;
        this.users = users;
        this.leaves = leaves;
        this.scope = scope;
        this.departments = departments;
    }

    /** Chỉ dùng trong test: cố định "bây giờ". Truyền null để trở lại đồng hồ thật. */
    void useClock(Clock fixed) {
        this.clock = fixed == null ? Clock.system(ZONE) : fixed;
    }

    LocalDate today() {
        return LocalDate.now(clock);
    }

    /** Ca áp dụng cho nhân viên: ca được gán, nếu không thì ca đầu tiên trong danh mục. */
    Optional<Shift> shiftOf(User user) {
        return user.getShift() != null ? Optional.of(user.getShift()) : shifts.findFirstByOrderByIdAsc();
    }

    // ---------- Nhân viên ----------

    @Transactional(readOnly = true)
    public MyMonth myMonth(Long userId, YearMonth month) {
        User user = user(userId);
        YearMonth m = month == null ? YearMonth.from(today()) : month;
        Map<LocalDate, String> holidays = calendar.holidays(m.atDay(1), m.atEndOfMonth());
        Row row = buildRows(List.of(user), m, holidays).get(0);
        return new MyMonth(m.toString(), calendar.standardDays(m), holidays, todayStatus(user), row);
    }

    private Today todayStatus(User user) {
        LocalDate day = today();
        Optional<Shift> shift = shiftOf(user);
        String off = offReason(user, day);
        DayRecord record = repository.findByUserIdAndWorkDate(user.getId(), day).map(this::record).orElse(null);
        boolean working = off == null;
        boolean canIn = working && shift.isPresent() && (record == null || record.checkIn() == null)
                && LocalTime.now(clock).isBefore(shift.get().getEndTime());
        boolean canOut = record != null && record.checkIn() != null;
        return new Today(day, working, off, shift.map(ShiftDtos.ShiftResponse::from).orElse(null), record, canIn, canOut);
    }

    /** Lý do không chấm công được trong ngày (null = chấm được). */
    private String offReason(User user, LocalDate day) {
        if (WorkCalendar.isWeekend(day)) return "Hôm nay là " + (day.getDayOfWeek().getValue() == 6 ? "thứ Bảy" : "Chủ nhật") + ", không cần chấm công";
        String holiday = calendar.holidays(day, day).get(day);
        if (holiday != null) return "Hôm nay là ngày lễ (" + holiday + "), không cần chấm công";
        if (user.getStatus() != EmployeeStatus.ACTIVE) return "Bạn đang tạm nghỉ, không chấm công trong thời gian này";
        if (!leaves.findApproved(List.of(user.getId()), day, day).isEmpty()) return "Hôm nay bạn có đơn nghỉ đã được duyệt";
        return null;
    }

    @Transactional
    public DayRecord checkIn(Long userId) {
        User user = user(userId);
        LocalDate day = today();
        String off = offReason(user, day);
        if (off != null) throw new BadRequestException(off);
        Shift shift = shiftOf(user).orElseThrow(() ->
                new BadRequestException("Chưa có ca làm việc nào, hãy liên hệ Phòng nhân sự"));
        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MINUTES);
        if (!LocalTime.now(clock).isBefore(shift.getEndTime())) {
            throw new BadRequestException("Đã hết giờ ca " + shift.getName() + " (" + HM.format(shift.getEndTime())
                    + "). Nếu bạn có làm hôm nay, hãy báo Phòng nhân sự để sửa công");
        }
        Attendance a = repository.findByUserIdAndWorkDate(userId, day).orElse(null);
        if (a != null && a.getCheckIn() != null) {
            throw new ConflictException("Bạn đã vào ca hôm nay lúc " + HM.format(LocalTime.ofInstant(a.getCheckIn(), ZONE)));
        }
        if (a == null) {
            a = new Attendance();
            a.setUser(user);
            a.setWorkDate(day);
        }
        a.setShift(shift);
        a.setCheckIn(now);
        recompute(a);
        return record(repository.save(a));
    }

    /** Ra ca; bấm lại thì lấy giờ ra mới nhất (ví dụ ra ca sớm rồi quay lại làm tiếp). */
    @Transactional
    public DayRecord checkOut(Long userId) {
        LocalDate day = today();
        Attendance a = repository.findByUserIdAndWorkDate(userId, day)
                .filter(x -> x.getCheckIn() != null)
                .orElseThrow(() -> new BadRequestException("Bạn chưa vào ca hôm nay"));
        Instant now = Instant.now(clock).truncatedTo(ChronoUnit.MINUTES);
        if (!now.isAfter(a.getCheckIn())) throw new BadRequestException("Giờ ra ca phải sau giờ vào ca");
        a.setCheckOut(now);
        recompute(a);
        return record(a);
    }

    // ---------- Bảng công ----------

    @Transactional(readOnly = true)
    public Timesheet timesheet(Filter filter, Long callerId, Pageable pageable) {
        YearMonth m = filter.month() == null ? YearMonth.from(today()) : filter.month();
        Pageable p = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by("employeeCode"));
        Page<User> page = users.findAll(employees(filter, m, callerId), p);
        Map<LocalDate, String> holidays = calendar.holidays(m.atDay(1), m.atEndOfMonth());
        List<Row> rows = buildRows(page.getContent(), m, holidays);
        PageResponse.Meta meta = new PageResponse.Meta(page.getNumber() + 1, page.getSize(), page.getTotalPages(),
                page.getTotalElements());
        return new Timesheet(m.toString(), calendar.standardDays(m), today(), holidays, meta, rows);
    }

    @Transactional(readOnly = true)
    public byte[] export(Filter filter, Long callerId) {
        YearMonth m = filter.month() == null ? YearMonth.from(today()) : filter.month();
        List<User> list = users.findAll(employees(filter, m, callerId), Sort.by("employeeCode"));
        Map<LocalDate, String> holidays = calendar.holidays(m.atDay(1), m.atEndOfMonth());
        List<Row> rows = buildRows(list, m, holidays);
        int days = m.lengthOfMonth();
        XlsxWriter x = new XlsxWriter("Bảng công " + m.getMonthValue() + "-" + m.getYear());
        int[] widths = new int[3 + days + 9];
        widths[0] = 10; widths[1] = 24; widths[2] = 22;
        for (int i = 3; i < 3 + days; i++) widths[i] = 5;
        for (int i = 3 + days; i < widths.length; i++) widths[i] = 11;
        x.widths(widths);
        x.boldRow(List.of("BẢNG CHẤM CÔNG THÁNG " + m.getMonthValue() + "/" + m.getYear()));
        x.row(List.of("Công chuẩn: " + calendar.standardDays(m) + " ngày. Ký hiệu: 1 / 0,5 / 0 = công ngày; P = phép năm; Ô = nghỉ ốm; "
                + "KL = nghỉ không lương; L = ngày lễ; V = vắng; trống = thứ Bảy, Chủ nhật hoặc ngày chưa tới"));
        List<Object> head = new ArrayList<>(List.of("Mã NV", "Họ và tên", "Phòng ban"));
        for (int d = 1; d <= days; d++) head.add(String.valueOf(d));
        head.addAll(List.of("Công chấm", "Phép năm", "Công tính lương", "Nghỉ ốm", "Không lương", "Lần trễ", "Phút trễ",
                "Lần về sớm", "Vắng"));
        x.boldRow(head);
        LocalDate today = today();
        for (Row r : rows) {
            Map<LocalDate, DayRecord> byDate = r.records().stream().collect(Collectors.toMap(DayRecord::date, d -> d));
            List<Object> line = new ArrayList<>(List.of(nz(r.employee().employeeCode()), r.employee().name(),
                    nz(r.employee().department())));
            for (int d = 1; d <= days; d++) line.add(symbol(m.atDay(d), r, byDate, holidays, today));
            Totals t = r.totals();
            line.addAll(List.of(t.workDays(), t.annualLeaveDays(), t.payableDays(), t.sickLeaveDays(), t.unpaidLeaveDays(),
                    t.lateCount(), t.lateMinutes(), t.earlyCount(), t.absentDays()));
            x.row(line);
        }
        return x.toBytes();
    }

    private static String symbol(LocalDate d, Row r, Map<LocalDate, DayRecord> byDate, Map<LocalDate, String> holidays,
                                 LocalDate today) {
        if (holidays.containsKey(d)) return "L";
        if (WorkCalendar.isWeekend(d)) return "";
        LeaveRequest.Type leave = r.leaves().get(d);
        if (leave != null) return switch (leave) { case ANNUAL -> "P"; case SICK -> "Ô"; case UNPAID -> "KL"; };
        DayRecord rec = byDate.get(d);
        if (rec != null && rec.checkIn() != null) return rec.workValue().stripTrailingZeros().toPlainString().replace('.', ',');
        if (!d.isBefore(today) || !employed(r.startDate(), r.resignDate(), d)) return "";
        return "V";
    }

    // ---------- Phòng nhân sự sửa công ----------

    @Transactional
    public DayRecord create(CreateRequest request, Long callerId) {
        User user = user(request.userId());
        if (user.getId().equals(callerId)) throw new BadRequestException(SELF_EDIT);
        if (!scope.canSee(callerId, user)) throw new ForbiddenException("Nhân viên này không thuộc phạm vi bạn quản lý");
        if (repository.findByUserIdAndWorkDate(user.getId(), request.workDate()).isPresent()) {
            throw new ConflictException("Ngày " + VN_DATE.format(request.workDate())
                    + " đã có dữ liệu chấm công, hãy sửa dòng đó thay vì thêm mới");
        }
        checkEditableDay(user, request.workDate());
        Attendance a = new Attendance();
        a.setUser(user);
        a.setWorkDate(request.workDate());
        a.setShift(shiftOf(user).orElseThrow(() -> new BadRequestException("Chưa có ca làm việc nào trong danh mục")));
        applyTimes(a, request.checkIn(), request.checkOut(), request.note());
        return record(repository.save(a));
    }

    @Transactional
    public DayRecord update(Long id, UpdateRequest request, Long callerId) {
        Attendance a = repository.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy ngày công có id " + id));
        if (a.getUser().getId().equals(callerId)) throw new BadRequestException(SELF_EDIT);
        if (!scope.canSee(callerId, a.getUser())) throw new ForbiddenException("Nhân viên này không thuộc phạm vi bạn quản lý");
        checkEditableDay(a.getUser(), a.getWorkDate());
        if (a.getShift() == null) a.setShift(shiftOf(a.getUser()).orElse(null));
        applyTimes(a, request.checkIn(), request.checkOut(), request.note());
        return record(a);
    }

    private void checkEditableDay(User user, LocalDate day) {
        if (day.isAfter(today())) throw new BadRequestException("Không sửa công cho ngày chưa tới");
        if (!calendar.isWorkingDay(day)) {
            throw new BadRequestException("Ngày " + VN_DATE.format(day) + " là thứ Bảy, Chủ nhật hoặc ngày lễ, không tính công");
        }
        if (!employed(user.getStartDate(), user.getResignDate(), day)) {
            throw new BadRequestException("Ngày " + VN_DATE.format(day) + " nhân viên chưa vào làm hoặc đã nghỉ việc");
        }
        if (!leaves.findApproved(List.of(user.getId()), day, day).isEmpty()) {
            throw new BadRequestException("Ngày " + VN_DATE.format(day) + " nhân viên có đơn nghỉ đã duyệt, không chấm công");
        }
    }

    private void applyTimes(Attendance a, LocalTime in, LocalTime out, String note) {
        if (out != null && in == null) throw new BadRequestException("Có giờ ra thì phải có giờ vào");
        if (in != null && out != null && !out.isAfter(in)) throw new BadRequestException("Giờ ra phải sau giờ vào");
        a.setCheckIn(in == null ? null : instant(a.getWorkDate(), in));
        a.setCheckOut(out == null ? null : instant(a.getWorkDate(), out));
        a.setNote(note.trim());
        recompute(a);
    }

    private void recompute(Attendance a) {
        if (a.getShift() == null) {
            a.setLateMinutes(0);
            a.setEarlyMinutes(0);
            a.setWorkValue(AttendanceCalc.NONE);
            return;
        }
        AttendanceCalc.Result r = AttendanceCalc.compute(a.getShift(), a.getWorkDate(), a.getCheckIn(), a.getCheckOut(), ZONE);
        a.setLateMinutes(r.lateMinutes());
        a.setEarlyMinutes(r.earlyMinutes());
        a.setWorkValue(r.workValue());
    }

    /** Tổng hợp công tháng của nhiều người (dùng cho kỳ lương): id nhân viên → tổng hợp. */
    @Transactional(readOnly = true)
    public Map<Long, Totals> monthTotals(List<User> list, YearMonth m) {
        Map<LocalDate, String> holidays = calendar.holidays(m.atDay(1), m.atEndOfMonth());
        Map<Long, Totals> result = new HashMap<>();
        for (Row r : buildRows(list, m, holidays)) result.put(r.employee().id(), r.totals());
        return result;
    }

    // ---------- Dựng dòng bảng công ----------

    private List<Row> buildRows(List<User> list, YearMonth m, Map<LocalDate, String> holidays) {
        if (list.isEmpty()) return List.of();
        LocalDate from = m.atDay(1);
        LocalDate to = m.atEndOfMonth();
        LocalDate today = today();
        List<Long> ids = list.stream().map(User::getId).toList();
        Map<Long, List<Attendance>> records = repository.findForUsers(ids, from, to).stream()
                .collect(Collectors.groupingBy(a -> a.getUser().getId()));
        Map<Long, Map<LocalDate, LeaveRequest.Type>> leaveDays = new HashMap<>();
        for (LeaveRequest l : leaves.findApproved(ids, from, to)) {
            Map<LocalDate, LeaveRequest.Type> map = leaveDays.computeIfAbsent(l.getUser().getId(), k -> new TreeMap<>());
            for (LocalDate d = max(l.getStartDate(), from); !d.isAfter(min(l.getEndDate(), to)); d = d.plusDays(1)) {
                if (!WorkCalendar.isWeekend(d) && !holidays.containsKey(d)) map.put(d, l.getType());
            }
        }
        List<Row> rows = new ArrayList<>();
        for (User u : list) {
            List<DayRecord> recs = records.getOrDefault(u.getId(), List.of()).stream()
                    .sorted(java.util.Comparator.comparing(Attendance::getWorkDate)).map(this::record).toList();
            Map<LocalDate, LeaveRequest.Type> lv = leaveDays.getOrDefault(u.getId(), Map.of());
            rows.add(new Row(employee(u), u.getStatus(), shiftOf(u).map(Shift::getName).orElse(null), u.getStartDate(), u.getResignDate(),
                    recs, lv, totals(u, m, recs, lv, holidays, today)));
        }
        return rows;
    }

    private static Totals totals(User u, YearMonth m, List<DayRecord> recs, Map<LocalDate, LeaveRequest.Type> lv,
                                 Map<LocalDate, String> holidays, LocalDate today) {
        BigDecimal work = recs.stream().map(DayRecord::workValue).reduce(BigDecimal.ZERO, BigDecimal::add).setScale(1, java.math.RoundingMode.HALF_UP);
        BigDecimal annual = count(lv.values(), LeaveRequest.Type.ANNUAL);
        int late = 0, lateMin = 0, early = 0, earlyMin = 0, missing = 0;
        Set<LocalDate> checked = new java.util.HashSet<>();
        for (DayRecord r : recs) {
            if (r.lateMinutes() > 0) { late++; lateMin += r.lateMinutes(); }
            if (r.earlyMinutes() > 0) { early++; earlyMin += r.earlyMinutes(); }
            if (r.checkIn() != null) checked.add(r.date());
            if (r.checkIn() != null && r.checkOut() == null && r.date().isBefore(today)) missing++;
        }
        int absent = 0;
        // Người đang tạm nghỉ không bị tính vắng (chưa lưu ngày bắt đầu tạm nghỉ)
        LocalDate stop = u.getStatus() == EmployeeStatus.ON_LEAVE ? m.atDay(1) : today;
        for (LocalDate d = m.atDay(1); !d.isAfter(m.atEndOfMonth()) && d.isBefore(stop); d = d.plusDays(1)) {
            if (WorkCalendar.isWeekend(d) || holidays.containsKey(d) || lv.containsKey(d) || checked.contains(d)) continue;
            if (employed(u.getStartDate(), u.getResignDate(), d)) absent++;
        }
        return new Totals(work, annual, count(lv.values(), LeaveRequest.Type.SICK), count(lv.values(), LeaveRequest.Type.UNPAID),
                work.add(annual), late, lateMin, early, earlyMin, missing, absent);
    }

    private static BigDecimal count(Collection<LeaveRequest.Type> types, LeaveRequest.Type type) {
        return BigDecimal.valueOf(types.stream().filter(type::equals).count()).setScale(1);
    }

    /** Nhân viên có mặt trên bảng công tháng m (đang làm hoặc nghỉ việc trong tháng) thuộc phạm vi người gọi. */
    private Specification<User> employees(Filter f, YearMonth m, Long callerId) {
        Optional<Set<Long>> visible = scope.departmentIds(callerId);
        Set<Long> filterDepts = f.departmentId() == null ? null : departments.withDescendants(Set.of(f.departmentId()));
        String kw = Texts.likePattern(f.keyword());
        LocalDate from = m.atDay(1);
        LocalDate to = m.atEndOfMonth();
        return (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            // Tài khoản hệ thống (không mã nhân viên, không phòng ban) không chấm công
            and.add(cb.or(cb.isNotNull(root.get("employeeCode")), cb.isNotNull(root.get("department"))));
            and.add(cb.or(cb.notEqual(root.get("status"), EmployeeStatus.RESIGNED),
                    cb.greaterThanOrEqualTo(root.get("resignDate"), from)));
            and.add(cb.or(cb.isNull(root.get("startDate")), cb.lessThanOrEqualTo(root.get("startDate"), to)));
            and.add(cb.or(cb.like(cb.lower(root.get("name")), kw, '!'), cb.like(cb.lower(cb.coalesce(root.get("employeeCode"), "")), kw, '!')));
            if (filterDepts != null) and.add(root.get("department").get("id").in(filterDepts));
            if (visible.isPresent()) {
                Predicate inDept = visible.get().isEmpty() ? cb.disjunction() : root.get("department").get("id").in(visible.get());
                and.add(cb.or(inDept, cb.equal(root.get("manager").get("id"), callerId), cb.equal(root.get("id"), callerId)));
            }
            return cb.and(and.toArray(Predicate[]::new));
        };
    }

    private DayRecord record(Attendance a) {
        return new DayRecord(a.getId(), a.getWorkDate(), a.getShift() == null ? null : a.getShift().getCode(),
                time(a.getCheckIn()), time(a.getCheckOut()), a.getLateMinutes(), a.getEarlyMinutes(), a.getWorkValue(), a.getNote());
    }

    private static Employee employee(User u) {
        return new Employee(u.getId(), u.getEmployeeCode(), u.getName(), u.getAvatar(),
                u.getDepartment() == null ? null : u.getDepartment().getName(),
                u.getPosition() == null ? null : u.getPosition().getName());
    }

    static boolean employed(LocalDate start, LocalDate resign, LocalDate day) {
        return (start == null || !day.isBefore(start)) && (resign == null || !day.isAfter(resign));
    }

    private static LocalTime time(Instant i) {
        return i == null ? null : LocalTime.ofInstant(i, ZONE).truncatedTo(ChronoUnit.MINUTES);
    }

    private static Instant instant(LocalDate day, LocalTime t) {
        return LocalDateTime.of(day, t.truncatedTo(ChronoUnit.MINUTES)).atZone(ZONE).toInstant();
    }

    private User user(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy nhân viên có id " + id));
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static LocalDate max(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    private static LocalDate min(LocalDate a, LocalDate b) {
        return a.isBefore(b) ? a : b;
    }
}
