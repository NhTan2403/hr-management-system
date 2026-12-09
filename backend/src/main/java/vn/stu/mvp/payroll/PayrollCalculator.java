package vn.stu.mvp.payroll;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Tính một phiếu lương theo thông số của kỳ (không đọc cơ sở dữ liệu, dễ kiểm tra bằng ví dụ tính tay).
 * <ol>
 *   <li>Công thực không vượt công chuẩn (công chuẩn đã trừ ngày lễ; công thực = công chấm + phép năm).</li>
 *   <li>Lương theo công = lương × công thực / công chuẩn.</li>
 *   <li>Bảo hiểm người lao động = tỷ lệ × min(lương, mức trần) — chỉ người thuộc diện đóng (có hợp đồng lao động)
 *       và tháng có dưới 14 ngày làm việc không hưởng lương.</li>
 *   <li>Người không thuộc diện đóng (thử việc, thực tập) được trả thêm khoản bằng phần bảo hiểm công ty phải đóng
 *       tính trên min(lương theo công, mức trần).</li>
 *   <li>Tổng thu nhập = lương theo công + phụ cấp + khoản bù bảo hiểm; thu nhập trong kỳ = tổng + thưởng.</li>
 *   <li>Thuế: lũy tiến trên (thu nhập − bảo hiểm − giảm trừ bản thân − giảm trừ người phụ thuộc × số người), không âm;
 *       hoặc khấu trừ cố định (thử việc, thực tập) = thuế suất × thu nhập khi thu nhập đạt ngưỡng.</li>
 *   <li>Khấu trừ bồi thường thiệt hại (vi phạm) trừ sau thuế, không giảm thu nhập tính thuế, tối đa 30% tiền lương
 *       thực trả của tháng sau khi trừ bảo hiểm, thuế (Điều 102, 129 Bộ luật Lao động 2019; luật cấm phạt tiền).</li>
 *   <li>Thực lĩnh = thu nhập − bảo hiểm − thuế − khấu trừ.</li>
 * </ol>
 */
public final class PayrollCalculator {

    /** Số ngày làm việc không hưởng lương trong tháng từ mức này trở lên thì tháng đó không đóng bảo hiểm. */
    public static final BigDecimal NO_INSURANCE_UNPAID_DAYS = new BigDecimal("14");

    public record Input(long baseSalary, long allowance, BigDecimal standardDays, BigDecimal actualDays, long bonus,
                        long penalty, int dependents, boolean insured, TaxMethod taxMethod) {
    }

    /** Tỷ lệ tối đa được khấu trừ vào tiền lương thực trả trong tháng. */
    public static final BigDecimal MAX_DEDUCTION_RATE = new BigDecimal("0.30");

    public record Result(BigDecimal actualDays, long earned, long insuranceAllowance, long gross, long insurance,
                         long taxableIncome, long tax, long penalty, long net) {
    }

    private PayrollCalculator() {
    }

    public static Result compute(Input in, PayrollPeriod p) {
        TaxTable table = TaxTable.parse(p.getTaxBrackets());
        BigDecimal standard = in.standardDays();
        BigDecimal actual = in.actualDays().min(standard).max(BigDecimal.ZERO);
        long earned = standard.signum() == 0 ? 0
                : round(BigDecimal.valueOf(in.baseSalary()).multiply(actual).divide(standard, 6, RoundingMode.HALF_UP));
        boolean contributes = in.insured() && standard.subtract(actual).compareTo(NO_INSURANCE_UNPAID_DAYS) < 0;
        long insurance = contributes
                ? round(BigDecimal.valueOf(Math.min(in.baseSalary(), p.getInsuranceSalaryCap())).multiply(p.getInsuranceRate()))
                : 0;
        long insuranceAllowance = in.insured() ? 0
                : round(BigDecimal.valueOf(Math.min(earned, p.getInsuranceSalaryCap())).multiply(p.getEmployerInsuranceRate()));
        long gross = earned + in.allowance() + insuranceAllowance;
        long income = gross + in.bonus();
        long taxable;
        long tax;
        if (in.taxMethod() == TaxMethod.FLAT) {
            taxable = Math.max(0, income);
            tax = taxable >= p.getFlatTaxThreshold() ? round(BigDecimal.valueOf(taxable).multiply(p.getFlatTaxRate())) : 0;
        } else {
            taxable = Math.max(0, income - insurance - p.getPersonalDeduction() - (long) in.dependents() * p.getDependentDeduction());
            tax = table.tax(taxable);
        }
        long afterTax = income - insurance - tax;
        long cap = Math.max(0, BigDecimal.valueOf(afterTax).multiply(MAX_DEDUCTION_RATE).setScale(0, RoundingMode.FLOOR).longValueExact());
        long penalty = Math.min(Math.max(0, in.penalty()), cap);
        return new Result(actual, earned, insuranceAllowance, gross, insurance, taxable, tax, penalty, afterTax - penalty);
    }

    private static long round(BigDecimal v) {
        return v.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
