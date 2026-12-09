package vn.stu.mvp.report;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class ReportDtos {

    private ReportDtos() {
    }

    /** Một nhóm và số lượng (nhân sự theo phòng ban, độ tuổi…). */
    public record Count(String label, long count) {
    }

    /**
     * Chi phí lương một tháng. cost = tổng thu nhập (kể cả thưởng, khoản bù bảo hiểm) + bảo hiểm phần công ty đóng.
     * byGroup: chi phí theo nhóm (phòng ban / công ty / loại nhân sự hiện tại của người nhận).
     */
    public record CostMonth(int month, String status, long headcount, long income, long employeeInsurance,
                            long employerInsurance, long tax, long net, long cost, Map<String, Long> byGroup) {
    }

    public record PayrollCost(int year, String groupBy, List<String> groups, List<CostMonth> months, long totalCost) {
    }

    public record Headcount(LocalDate date, long total, List<Count> byDepartment, List<Count> byCompany,
                            List<Count> byEmploymentType, List<Count> byGender, List<Count> byAge) {
    }

    public record TurnoverMonth(int month, long hires, long leaves, long headcountEnd) {
    }

    /** rate: số người nghỉ việc trong năm ÷ số nhân sự bình quân cuối các tháng (%), làm tròn 1 chữ số. */
    public record Turnover(int year, List<TurnoverMonth> months, long totalHires, long totalLeaves, double rate) {
    }

    public record ExpiringContract(Long contractId, String contractNo, Long employeeId, String employeeCode, String name,
                                   String department, String type, LocalDate endDate, long daysLeft, boolean hasDraftRenewal) {
    }

    public record LateDepartment(String department, long workDays, long lateCount, long lateMinutes, double rate) {
    }

    public record LatePerson(Long employeeId, String employeeCode, String name, String department, long lateCount,
                             long lateMinutes) {
    }

    /** rate: số lần đi trễ ÷ số ngày có chấm công (%). */
    public record Lateness(String month, long workDays, long lateCount, double rate, List<LateDepartment> byDepartment,
                           List<LatePerson> top) {
    }
}
