package vn.stu.mvp.report;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Period;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.attendance.Attendance;
import vn.stu.mvp.attendance.AttendanceRepository;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.XlsxWriter;
import vn.stu.mvp.contract.Contract;
import vn.stu.mvp.contract.ContractRepository;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.contract.ContractStatus;
import vn.stu.mvp.payroll.PayrollPeriod;
import vn.stu.mvp.payroll.PayrollPeriodRepository;
import vn.stu.mvp.payroll.Payslip;
import vn.stu.mvp.payroll.PayslipRepository;
import vn.stu.mvp.report.ReportDtos.Count;
import vn.stu.mvp.report.ReportDtos.CostMonth;
import vn.stu.mvp.report.ReportDtos.ExpiringContract;
import vn.stu.mvp.report.ReportDtos.Headcount;
import vn.stu.mvp.report.ReportDtos.LateDepartment;
import vn.stu.mvp.report.ReportDtos.LatePerson;
import vn.stu.mvp.report.ReportDtos.Lateness;
import vn.stu.mvp.report.ReportDtos.PayrollCost;
import vn.stu.mvp.report.ReportDtos.Turnover;
import vn.stu.mvp.report.ReportDtos.TurnoverMonth;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Báo cáo chỉ đọc (DESIGN_V3 – M10): chi phí lương theo tháng, cơ cấu nhân sự, biến động vào / nghỉ,
 * hợp đồng sắp hết hạn, tỷ lệ đi trễ. Chỉ tính nhân viên (có mã nhân viên hoặc phòng ban), bỏ tài khoản hệ thống.
 */
@Service
public class ReportService {

    static final Map<String, String> TYPE_LABELS = Map.of("FULL_TIME", "Toàn thời gian", "PART_TIME", "Bán thời gian",
            "PROBATION", "Thử việc", "INTERN", "Thực tập");
    static final Map<String, String> GENDER_LABELS = Map.of("MALE", "Nam", "FEMALE", "Nữ", "OTHER", "Khác");
    static final Map<String, String> CONTRACT_LABELS = Map.of("PROBATION", "Thử việc", "FIXED_TERM", "Xác định thời hạn",
            "INDEFINITE", "Không xác định thời hạn");
    private static final String NONE = "Chưa xác định";

    private final UserRepository users;
    private final PayrollPeriodRepository periods;
    private final PayslipRepository payslips;
    private final ContractRepository contracts;
    private final AttendanceRepository attendances;

    public ReportService(UserRepository users, PayrollPeriodRepository periods, PayslipRepository payslips,
                         ContractRepository contracts, AttendanceRepository attendances) {
        this.users = users;
        this.periods = periods;
        this.payslips = payslips;
        this.contracts = contracts;
        this.attendances = attendances;
    }

    private List<User> employees() {
        return users.findAll().stream().filter(u -> u.getEmployeeCode() != null || u.getDepartment() != null).toList();
    }

    // ---------- Chi phí lương ----------

    @Transactional(readOnly = true)
    public PayrollCost payrollCost(int year, String groupBy) {
        Function<User, String> key = grouping(groupBy);
        List<PayrollPeriod> list = periods.findAll().stream().filter(p -> p.getYear() == year)
                .sorted(Comparator.comparingInt(PayrollPeriod::getMonth)).toList();
        Set<String> groups = new java.util.TreeSet<>();
        List<CostMonth> months = new ArrayList<>();
        long total = 0;
        for (PayrollPeriod p : list) {
            long head = 0, income = 0, ins = 0, employer = 0, tax = 0, net = 0;
            Map<String, Long> byGroup = new TreeMap<>();
            for (Payslip s : payslips.findByPeriodId(p.getId())) {
                long er = s.getInsurance() > 0 && p.getInsuranceRate().signum() > 0
                        ? BigDecimal.valueOf(s.getInsurance()).multiply(p.getEmployerInsuranceRate())
                                .divide(p.getInsuranceRate(), 0, RoundingMode.HALF_UP).longValueExact()
                        : 0;
                long inc = s.getGrossSalary() + s.getBonus();
                head++;
                income += inc;
                ins += s.getInsurance();
                employer += er;
                tax += s.getPersonalIncomeTax();
                net += s.getNetSalary();
                String g = key.apply(s.getUser());
                groups.add(g);
                byGroup.merge(g, inc + er, Long::sum);
            }
            long cost = income + employer;
            total += cost;
            months.add(new CostMonth(p.getMonth(), p.getStatus().name(), head, income, ins, employer, tax, net, cost, byGroup));
        }
        return new PayrollCost(year, groupBy, new ArrayList<>(groups), months, total);
    }

    private static Function<User, String> grouping(String groupBy) {
        return switch (groupBy == null ? "department" : groupBy) {
            case "department" -> u -> u.getDepartment() == null ? NONE : u.getDepartment().getName();
            case "company" -> u -> u.getCompany() == null ? NONE : u.getCompany().getName();
            case "employmentType" -> u -> u.getEmploymentType() == null ? NONE : TYPE_LABELS.get(u.getEmploymentType().name());
            default -> throw new BadRequestException("Nhóm theo department, company hoặc employmentType");
        };
    }

    // ---------- Cơ cấu nhân sự ----------

    @Transactional(readOnly = true)
    public Headcount headcount() {
        LocalDate today = ContractService.today();
        List<User> active = employees().stream().filter(u -> u.getStatus() != EmployeeStatus.RESIGNED).toList();
        return new Headcount(today, active.size(),
                count(active, u -> u.getDepartment() == null ? NONE : u.getDepartment().getName(), true),
                count(active, u -> u.getCompany() == null ? NONE : u.getCompany().getName(), true),
                count(active, u -> u.getEmploymentType() == null ? NONE : TYPE_LABELS.get(u.getEmploymentType().name()), true),
                count(active, u -> u.getGender() == null ? NONE : GENDER_LABELS.get(u.getGender().name()), true),
                ageBands(active, today));
    }

    private static List<Count> count(List<User> list, Function<User, String> key, boolean sortByCount) {
        Map<String, Long> map = list.stream().collect(Collectors.groupingBy(key, TreeMap::new, Collectors.counting()));
        List<Count> result = new ArrayList<>(map.entrySet().stream().map(e -> new Count(e.getKey(), e.getValue())).toList());
        if (sortByCount) result.sort(Comparator.comparingLong(Count::count).reversed().thenComparing(Count::label));
        return result;
    }

    private static List<Count> ageBands(List<User> list, LocalDate today) {
        String[] labels = {"Dưới 25", "25 – 34", "35 – 44", "45 – 54", "Từ 55", NONE};
        long[] counts = new long[labels.length];
        for (User u : list) {
            if (u.getDateOfBirth() == null) { counts[5]++; continue; }
            int age = Period.between(u.getDateOfBirth(), today).getYears();
            counts[age < 25 ? 0 : age < 35 ? 1 : age < 45 ? 2 : age < 55 ? 3 : 4]++;
        }
        List<Count> result = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) if (i < 5 || counts[i] > 0) result.add(new Count(labels[i], counts[i]));
        return result;
    }

    // ---------- Biến động ----------

    @Transactional(readOnly = true)
    public Turnover turnover(int year) {
        List<User> all = employees();
        LocalDate today = ContractService.today();
        List<TurnoverMonth> months = new ArrayList<>();
        long hires = 0, leaves = 0, headSum = 0;
        int counted = 0;
        for (int m = 1; m <= 12; m++) {
            YearMonth ym = YearMonth.of(year, m);
            if (ym.isAfter(YearMonth.from(today))) break;
            LocalDate from = ym.atDay(1);
            LocalDate end = ym.atEndOfMonth();
            long h = all.stream().filter(u -> u.getStartDate() != null && !u.getStartDate().isBefore(from) && !u.getStartDate().isAfter(end)).count();
            long l = all.stream().filter(u -> u.getResignDate() != null && !u.getResignDate().isBefore(from) && !u.getResignDate().isAfter(end)).count();
            long head = all.stream().filter(u -> (u.getStartDate() == null || !u.getStartDate().isAfter(end))
                    && (u.getResignDate() == null || u.getResignDate().isAfter(end))).count();
            months.add(new TurnoverMonth(m, h, l, head));
            hires += h;
            leaves += l;
            headSum += head;
            counted++;
        }
        double avg = counted == 0 ? 0 : (double) headSum / counted;
        double rate = avg == 0 ? 0 : Math.round(leaves * 1000.0 / avg) / 10.0;
        return new Turnover(year, months, hires, leaves, rate);
    }

    // ---------- Hợp đồng sắp hết hạn ----------

    @Transactional(readOnly = true)
    public List<ExpiringContract> expiringContracts(int days) {
        if (days < 1 || days > 365) throw new BadRequestException("Số ngày từ 1 đến 365");
        LocalDate today = ContractService.today();
        List<Contract> all = contracts.findAll();
        Set<Long> drafts = new HashSet<>();
        all.stream().filter(c -> c.getStatus() == ContractStatus.DRAFT).forEach(c -> drafts.add(c.getUser().getId()));
        return all.stream()
                .filter(c -> c.getStatus() == ContractStatus.ACTIVE && c.getEndDate() != null
                        && !c.getEndDate().isBefore(today) && !c.getEndDate().isAfter(today.plusDays(days)))
                .sorted(Comparator.comparing(Contract::getEndDate))
                .map(c -> {
                    User u = c.getUser();
                    return new ExpiringContract(c.getId(), c.getContractNo(), u.getId(), u.getEmployeeCode(), u.getName(),
                            u.getDepartment() == null ? null : u.getDepartment().getName(), CONTRACT_LABELS.get(c.getType().name()),
                            c.getEndDate(), ChronoUnit.DAYS.between(today, c.getEndDate()), drafts.contains(u.getId()));
                }).toList();
    }

    // ---------- Đi trễ ----------

    @Transactional(readOnly = true)
    public Lateness lateness(YearMonth month) {
        List<User> people = employees();
        Map<Long, User> byId = people.stream().collect(Collectors.toMap(User::getId, u -> u));
        List<Attendance> records = people.isEmpty() ? List.of()
                : attendances.findForUsers(byId.keySet(), month.atDay(1), month.atEndOfMonth()).stream()
                        .filter(a -> a.getCheckIn() != null).toList();
        Map<String, long[]> dept = new TreeMap<>();
        Map<Long, long[]> person = new LinkedHashMap<>();
        long late = 0;
        for (Attendance a : records) {
            User u = byId.get(a.getUser().getId());
            String d = u.getDepartment() == null ? NONE : u.getDepartment().getName();
            long[] s = dept.computeIfAbsent(d, k -> new long[3]);
            s[0]++;
            if (a.getLateMinutes() > 0) {
                s[1]++;
                s[2] += a.getLateMinutes();
                late++;
                long[] p = person.computeIfAbsent(u.getId(), k -> new long[2]);
                p[0]++;
                p[1] += a.getLateMinutes();
            }
        }
        List<LateDepartment> byDept = dept.entrySet().stream()
                .map(e -> new LateDepartment(e.getKey(), e.getValue()[0], e.getValue()[1], e.getValue()[2], pct(e.getValue()[1], e.getValue()[0])))
                .sorted(Comparator.comparingDouble(LateDepartment::rate).reversed()).toList();
        List<LatePerson> top = person.entrySet().stream()
                .map(e -> {
                    User u = byId.get(e.getKey());
                    return new LatePerson(u.getId(), u.getEmployeeCode(), u.getName(),
                            u.getDepartment() == null ? null : u.getDepartment().getName(), e.getValue()[0], e.getValue()[1]);
                })
                .sorted(Comparator.comparingLong(LatePerson::lateCount).reversed().thenComparing(Comparator.comparingLong(LatePerson::lateMinutes).reversed()))
                .limit(10).toList();
        return new Lateness(month.toString(), records.size(), late, pct(late, records.size()), byDept, top);
    }

    private static double pct(long part, long whole) {
        return whole == 0 ? 0 : Math.round(part * 1000.0 / whole) / 10.0;
    }

    // ---------- Xuất Excel ----------

    @Transactional(readOnly = true)
    public byte[] export(String name, Integer year, String groupBy, Integer days, YearMonth month) {
        int y = year == null ? ContractService.today().getYear() : year;
        XlsxWriter x;
        switch (name) {
            case "payroll-cost" -> {
                PayrollCost r = payrollCost(y, groupBy);
                x = new XlsxWriter("Chi phí lương " + y);
                x.boldRow(List.of("CHI PHÍ LƯƠNG NĂM " + y + " (đồng; chi phí = tổng thu nhập + bảo hiểm công ty đóng)"));
                List<Object> head = new ArrayList<>(List.of("Tháng", "Trạng thái", "Số người", "Tổng thu nhập", "BH người lao động",
                        "BH công ty", "Thuế TNCN", "Thực lĩnh", "Chi phí"));
                head.addAll(r.groups());
                x.boldRow(head);
                for (CostMonth m : r.months()) {
                    List<Object> row = new ArrayList<>(List.of(m.month() + "/" + y, m.status().equals("LOCKED") ? "Đã chốt" : "Nháp",
                            m.headcount(), m.income(), m.employeeInsurance(), m.employerInsurance(), m.tax(), m.net(), m.cost()));
                    for (String g : r.groups()) row.add(m.byGroup().getOrDefault(g, 0L));
                    x.row(row);
                }
                x.boldRow(List.of("Tổng", "", "", "", "", "", "", "", r.totalCost()));
            }
            case "headcount" -> {
                Headcount r = headcount();
                x = new XlsxWriter("Nhân sự");
                x.boldRow(List.of("CƠ CẤU NHÂN SỰ NGÀY " + r.date() + " — tổng " + r.total() + " người"));
                section(x, "Theo phòng ban", r.byDepartment());
                section(x, "Theo công ty", r.byCompany());
                section(x, "Theo loại nhân sự", r.byEmploymentType());
                section(x, "Theo giới tính", r.byGender());
                section(x, "Theo độ tuổi", r.byAge());
            }
            case "turnover" -> {
                Turnover r = turnover(y);
                x = new XlsxWriter("Biến động " + y);
                x.boldRow(List.of("BIẾN ĐỘNG NHÂN SỰ NĂM " + y + " — tỷ lệ nghỉ việc " + r.rate() + "%"));
                x.boldRow(List.of("Tháng", "Vào mới", "Nghỉ việc", "Nhân sự cuối tháng"));
                for (TurnoverMonth m : r.months()) x.row(List.of(m.month() + "/" + y, m.hires(), m.leaves(), m.headcountEnd()));
                x.boldRow(List.of("Tổng", r.totalHires(), r.totalLeaves(), ""));
            }
            case "contracts-expiring" -> {
                int d = days == null ? 60 : days;
                x = new XlsxWriter("Hợp đồng sắp hết hạn");
                x.boldRow(List.of("HỢP ĐỒNG HẾT HẠN TRONG " + d + " NGÀY TỚI"));
                x.boldRow(List.of("Số hợp đồng", "Mã NV", "Họ và tên", "Phòng ban", "Loại", "Ngày hết hạn", "Còn (ngày)", "Đã có nháp gia hạn"));
                for (ExpiringContract c : expiringContracts(d)) {
                    x.row(List.of(c.contractNo(), nz(c.employeeCode()), c.name(), nz(c.department()), c.type(), c.endDate().toString(),
                            c.daysLeft(), c.hasDraftRenewal() ? "Có" : "Chưa"));
                }
            }
            case "lateness" -> {
                YearMonth m = month == null ? YearMonth.from(ContractService.today()) : month;
                Lateness r = lateness(m);
                x = new XlsxWriter("Đi trễ " + m);
                x.boldRow(List.of("TỶ LỆ ĐI TRỄ THÁNG " + m.getMonthValue() + "/" + m.getYear() + " — " + r.rate() + "%"));
                x.boldRow(List.of("Phòng ban", "Ngày có chấm công", "Lần đi trễ", "Phút trễ", "Tỷ lệ (%)"));
                for (LateDepartment d : r.byDepartment()) x.row(List.of(d.department(), d.workDays(), d.lateCount(), d.lateMinutes(), d.rate()));
                x.row(List.of());
                x.boldRow(List.of("Mã NV", "Họ và tên", "Phòng ban", "Lần đi trễ", "Phút trễ"));
                for (LatePerson p : r.top()) x.row(List.of(nz(p.employeeCode()), p.name(), nz(p.department()), p.lateCount(), p.lateMinutes()));
            }
            default -> throw new BadRequestException("Không có báo cáo " + name);
        }
        return x.toBytes();
    }

    private static void section(XlsxWriter x, String title, List<Count> rows) {
        x.row(List.of());
        x.boldRow(List.of(title, "Số người"));
        for (Count c : rows) x.row(List.of(c.label(), c.count()));
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
