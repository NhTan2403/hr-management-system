package vn.stu.mvp.payroll;

import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.attendance.AttendanceDtos.Totals;
import vn.stu.mvp.attendance.AttendanceService;
import vn.stu.mvp.attendance.WorkCalendar;
import vn.stu.mvp.common.BadRequestException;
import vn.stu.mvp.common.ConflictException;
import vn.stu.mvp.common.NotFoundException;
import vn.stu.mvp.common.PageResponse;
import vn.stu.mvp.common.Texts;
import vn.stu.mvp.common.XlsxWriter;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.department.DepartmentService;
import vn.stu.mvp.payroll.PayrollDtos.CreateRequest;
import vn.stu.mvp.payroll.PayrollDtos.PayslipResponse;
import vn.stu.mvp.payroll.PayrollDtos.PeriodResponse;
import vn.stu.mvp.profile.DependentRepository;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.EmploymentType;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Kỳ lương (DESIGN_V3 – M7): tạo kỳ tháng → tính phiếu lương cho mọi người có lương làm việc trong tháng
 * (kể cả nghỉ việc giữa tháng) → tính lại khi còn nháp → chốt (không sửa, không tính lại).
 * Công thực lấy từ bảng công (công chấm + phép năm); thông số thuế, bảo hiểm từ cấu hình, lưu vào kỳ.
 */
@Service
public class PayrollService {

    private final PayrollPeriodRepository periods;
    private final PayslipRepository payslips;
    private final UserRepository users;
    private final WorkCalendar calendar;
    private final AttendanceService attendance;
    private final DependentRepository dependents;
    private final PayrollSettings settings;
    private final PayrollAdjustments adjustments;
    private final DepartmentService departments;

    public PayrollService(PayrollPeriodRepository periods, PayslipRepository payslips, UserRepository users,
                          WorkCalendar calendar, AttendanceService attendance, DependentRepository dependents,
                          PayrollSettings settings, PayrollAdjustments adjustments, DepartmentService departments) {
        this.periods = periods;
        this.payslips = payslips;
        this.users = users;
        this.calendar = calendar;
        this.attendance = attendance;
        this.dependents = dependents;
        this.settings = settings;
        this.adjustments = adjustments;
        this.departments = departments;
    }

    // ---------- Kỳ lương ----------

    @Transactional(readOnly = true)
    public PageResponse<PeriodResponse> findAll(Integer year, Pageable pageable) {
        Pageable p = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Order.desc("year"), Sort.Order.desc("month")));
        return PageResponse.from(periods.search(year, p).map(this::view));
    }

    @Transactional(readOnly = true)
    public PeriodResponse findById(Long id) {
        return view(get(id));
    }

    @Transactional
    public PeriodResponse create(CreateRequest r) {
        YearMonth m = YearMonth.of(r.year(), r.month());
        if (m.isAfter(YearMonth.from(ContractService.today()))) {
            throw new BadRequestException("Chưa tới tháng " + label(m) + ", chưa lập kỳ lương được");
        }
        if (periods.existsByYearAndMonth(r.year(), r.month())) {
            throw new ConflictException("Đã có kỳ lương tháng " + label(m));
        }
        PayrollPeriod p = new PayrollPeriod();
        p.setYear(r.year());
        p.setMonth(r.month());
        p.setStandardDays(BigDecimal.valueOf(calendar.standardDays(m)).setScale(1));
        p.useSettings(settings);
        periods.save(p);
        calculate(p);
        return view(p);
    }

    /** Tính lại toàn bộ phiếu lương (theo bảng công, hồ sơ, thông số hiện hành) khi kỳ còn nháp. */
    @Transactional
    public PeriodResponse recalculate(Long id) {
        PayrollPeriod p = draft(id, "tính lại");
        p.setStandardDays(BigDecimal.valueOf(calendar.standardDays(p.yearMonth())).setScale(1));
        p.useSettings(settings);
        payslips.deleteByPeriodId(p.getId());
        payslips.flush();
        calculate(p);
        return view(p);
    }

    @Transactional
    public PeriodResponse lock(Long id, Long callerId) {
        PayrollPeriod p = draft(id, "chốt");
        if (payslips.countByPeriodId(p.getId()) == 0) throw new BadRequestException("Kỳ lương chưa có phiếu lương nào, chưa chốt được");
        if (!p.yearMonth().atEndOfMonth().isBefore(ContractService.today())) {
            throw new BadRequestException("Tháng " + label(p.yearMonth()) + " chưa kết thúc; chỉ chốt kỳ lương sau ngày cuối tháng");
        }
        p.setStatus(PayrollStatus.LOCKED);
        p.setLockedBy(users.getReferenceById(callerId));
        p.setLockedAt(Instant.now());
        return view(p);
    }

    @Transactional
    public void delete(Long id) {
        PayrollPeriod p = draft(id, "xóa");
        payslips.deleteByPeriodId(p.getId());
        periods.delete(p);
    }

    // ---------- Phiếu lương ----------

    @Transactional(readOnly = true)
    public PageResponse<PayslipResponse> payslips(Long periodId, String keyword, Long departmentId, Pageable pageable) {
        get(periodId);
        Set<Long> deptIds = departmentId == null ? null : departments.withDescendants(Set.of(departmentId));
        String kw = Texts.likePattern(keyword);
        Specification<Payslip> spec = (root, query, cb) -> {
            List<Predicate> and = new ArrayList<>();
            var user = root.join("user");
            and.add(cb.equal(root.get("period").get("id"), periodId));
            and.add(cb.or(cb.like(cb.lower(user.get("name")), kw, '!'),
                    cb.like(cb.lower(cb.coalesce(user.get("employeeCode"), "")), kw, '!')));
            if (deptIds != null) and.add(user.get("department").get("id").in(deptIds));
            return cb.and(and.toArray(Predicate[]::new));
        };
        Pageable p = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by("user.employeeCode"));
        return PageResponse.from(payslips.findAll(spec, p).map(PayslipResponse::from));
    }

    /** Phiếu lương của tôi ở các kỳ đã chốt. */
    @Transactional(readOnly = true)
    public List<PayslipResponse> mine(Long userId) {
        return payslips.findLockedByUser(userId).stream().map(PayslipResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public byte[] export(Long id) {
        PayrollPeriod p = get(id);
        List<Payslip> list = new ArrayList<>(payslips.findByPeriodId(p.getId()));
        list.sort(java.util.Comparator.comparing(s -> s.getUser().getEmployeeCode() == null ? "" : s.getUser().getEmployeeCode()));
        XlsxWriter x = new XlsxWriter("Bảng lương " + p.getMonth() + "-" + p.getYear());
        x.widths(10, 24, 22, 13, 11, 8, 8, 13, 12, 13, 11, 11, 12, 6, 13, 12, 13);
        x.boldRow(List.of("BẢNG LƯƠNG THÁNG " + p.getMonth() + "/" + p.getYear()
                + (p.getStatus() == PayrollStatus.LOCKED ? " (đã chốt)" : " (nháp)")));
        x.row(List.of("Công chuẩn " + p.getStandardDays().stripTrailingZeros().toPlainString() + " ngày; giảm trừ bản thân "
                + p.getPersonalDeduction() + ", người phụ thuộc " + p.getDependentDeduction() + "; bảo hiểm "
                + p.getInsuranceRate().multiply(BigDecimal.valueOf(100)).stripTrailingZeros().toPlainString() + "% (trần "
                + p.getInsuranceSalaryCap() + "); đơn vị: đồng"));
        x.boldRow(List.of("Mã NV", "Họ và tên", "Phòng ban", "Lương", "Phụ cấp", "Công", "Công chuẩn", "Lương theo công",
                "Bù bảo hiểm", "Tổng thu nhập", "Thưởng", "Khấu trừ bồi thường", "Bảo hiểm", "NPT", "Thu nhập tính thuế", "Thuế TNCN", "Thực lĩnh"));
        long[] sum = new long[9];
        for (Payslip s : list) {
            PayslipResponse r = PayslipResponse.from(s);
            x.row(List.of(nz(r.employee().employeeCode()), r.employee().name(), nz(r.employee().department()), r.baseSalary(),
                    r.allowance(), r.actualDays(), r.standardDays(), r.earnedSalary(), r.insuranceAllowance(), r.grossSalary(),
                    r.bonus(), r.penalty(), r.insurance(), r.dependentsCount(), r.taxableIncome(), r.personalIncomeTax(), r.netSalary()));
            long[] v = {r.earnedSalary(), r.insuranceAllowance(), r.grossSalary(), r.bonus(), r.penalty(), r.insurance(),
                    r.taxableIncome(), r.personalIncomeTax(), r.netSalary()};
            for (int i = 0; i < v.length; i++) sum[i] += v[i];
        }
        x.boldRow(List.of("", "Tổng cộng (" + list.size() + " người)", "", "", "", "", "", sum[0], sum[1], sum[2], sum[3], sum[4],
                sum[5], "", sum[6], sum[7], sum[8]));
        return x.toBytes();
    }

    // ---------- Tính ----------

    private void calculate(PayrollPeriod p) {
        YearMonth m = p.yearMonth();
        List<User> people = users.findAll(payable(m), Sort.by("employeeCode"));
        if (people.isEmpty()) {
            p.setCalculatedAt(Instant.now());
            return;
        }
        List<Long> ids = people.stream().map(User::getId).toList();
        Map<Long, Totals> totals = attendance.monthTotals(people, m);
        Map<Long, Long> deps = dependents.countTaxDeduction(ids);
        Map<Long, PayrollAdjustments.Amounts> adj = adjustments.forMonth(ids, m);
        List<Payslip> list = new ArrayList<>();
        for (User u : people) {
            Totals t = totals.get(u.getId());
            BigDecimal actual = t == null ? BigDecimal.ZERO : t.payableDays();
            PayrollAdjustments.Amounts a = adj.getOrDefault(u.getId(), new PayrollAdjustments.Amounts(0, 0));
            boolean contract = u.getEmploymentType() != EmploymentType.PROBATION && u.getEmploymentType() != EmploymentType.INTERN;
            int depCount = deps.getOrDefault(u.getId(), 0L).intValue();
            PayrollCalculator.Input in = new PayrollCalculator.Input(u.getBaseSalary(), nz(u.getAllowance()), p.getStandardDays(),
                    actual, a.bonus(), a.penalty(), depCount, contract, contract ? TaxMethod.PROGRESSIVE : TaxMethod.FLAT);
            PayrollCalculator.Result res = PayrollCalculator.compute(in, p);
            Payslip s = new Payslip();
            s.setPeriod(p);
            s.setUser(u);
            s.setBaseSalary(u.getBaseSalary());
            s.setAllowance(nz(u.getAllowance()));
            s.setStandardDays(p.getStandardDays());
            s.setActualDays(res.actualDays().setScale(1, java.math.RoundingMode.HALF_UP));
            s.setInsuranceAllowance(res.insuranceAllowance());
            s.setGrossSalary(res.gross());
            s.setBonus(a.bonus());
            s.setPenalty(res.penalty());
            s.setInsurance(res.insurance());
            s.setDependentsCount(depCount);
            s.setTaxMethod(in.taxMethod());
            s.setTaxableIncome(res.taxableIncome());
            s.setPersonalIncomeTax(res.tax());
            s.setNetSalary(res.net());
            list.add(s);
        }
        payslips.saveAll(list);
        p.setCalculatedAt(Instant.now());
    }

    /**
     * Người được tính lương tháng m: có lương, có mã nhân viên hoặc phòng ban, đã vào làm trước cuối tháng,
     * chưa nghỉ việc hoặc nghỉ việc trong / sau tháng đó.
     */
    private static Specification<User> payable(YearMonth m) {
        LocalDate from = m.atDay(1);
        LocalDate to = m.atEndOfMonth();
        return (root, query, cb) -> cb.and(
                cb.isNotNull(root.get("baseSalary")), cb.greaterThan(root.get("baseSalary"), 0L),
                cb.or(cb.isNotNull(root.get("employeeCode")), cb.isNotNull(root.get("department"))),
                cb.or(cb.isNull(root.get("startDate")), cb.lessThanOrEqualTo(root.get("startDate"), to)),
                cb.or(cb.notEqual(root.get("status"), EmployeeStatus.RESIGNED), cb.greaterThanOrEqualTo(root.get("resignDate"), from)));
    }

    private PayrollPeriod draft(Long id, String action) {
        PayrollPeriod p = get(id);
        if (p.getStatus() == PayrollStatus.LOCKED) {
            throw new BadRequestException("Kỳ lương tháng " + label(p.yearMonth()) + " đã chốt, không " + action + " được");
        }
        return p;
    }

    private PeriodResponse view(PayrollPeriod p) {
        return PeriodResponse.from(p, payslips.totals(p.getId()).get(0));
    }

    private PayrollPeriod get(Long id) {
        return periods.findById(id).orElseThrow(() -> new NotFoundException("Không tìm thấy kỳ lương có id " + id));
    }

    private static String label(YearMonth m) {
        return m.getMonthValue() + "/" + m.getYear();
    }

    private static long nz(Long v) {
        return v == null ? 0 : v;
    }

    private static String nz(String v) {
        return v == null ? "" : v;
    }
}
