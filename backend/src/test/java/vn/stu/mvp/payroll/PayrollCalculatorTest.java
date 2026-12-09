package vn.stu.mvp.payroll;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/**
 * Ví dụ tính tay một phiếu lương với thông số mặc định 2026: giảm trừ 15.500.000 / 6.200.000, bảo hiểm 10,5% (trần
 * 46.800.000), phần công ty 21,5%, biểu 5 bậc, khấu trừ 10% từ 5.000.000. Công chuẩn 22 ngày.
 */
class PayrollCalculatorTest {

    static final BigDecimal STD = new BigDecimal("22");

    static PayrollPeriod period() {
        PayrollPeriod p = new PayrollPeriod();
        p.useSettings(new PayrollSettings(15_500_000, 6_200_000, new BigDecimal("0.105"),
                "10000000:0.05,30000000:0.10,60000000:0.20,100000000:0.30,:0.35", new BigDecimal("0.215"), 46_800_000,
                new BigDecimal("0.10"), 5_000_000));
        return p;
    }

    static PayrollCalculator.Result calc(long base, long allowance, String actual, int dependents, boolean contract) {
        return PayrollCalculator.compute(new PayrollCalculator.Input(base, allowance, STD, new BigDecimal(actual), 0, 0,
                dependents, contract, contract ? TaxMethod.PROGRESSIVE : TaxMethod.FLAT), period());
    }

    @Test
    void ordinaryEmployeeBelowDeductionPaysNoTax() {
        // 15tr + phụ cấp 1tr, đủ công: bảo hiểm 15tr × 10,5% = 1.575.000
        // thu nhập tính thuế = 16.000.000 − 1.575.000 − 15.500.000 < 0 → 0; thực lĩnh = 16.000.000 − 1.575.000 = 14.425.000
        var r = calc(15_000_000, 1_000_000, "22", 0, true);
        assertThat(r.insurance()).isEqualTo(1_575_000);
        assertThat(r.taxableIncome()).isZero();
        assertThat(r.tax()).isZero();
        assertThat(r.net()).isEqualTo(14_425_000);
    }

    @Test
    void bracketTwo() {
        // 40tr, không người phụ thuộc: bảo hiểm 4.200.000; tính thuế 40 − 4,2 − 15,5 = 20.300.000
        // thuế = 10tr × 5% + 10,3tr × 10% = 500.000 + 1.030.000 = 1.530.000; thực lĩnh 40.000.000 − 4.200.000 − 1.530.000 = 34.270.000
        var r = calc(40_000_000, 0, "22", 0, true);
        assertThat(r.taxableIncome()).isEqualTo(20_300_000);
        assertThat(r.tax()).isEqualTo(1_530_000);
        assertThat(r.net()).isEqualTo(34_270_000);
    }

    @Test
    void bracketThreeWithDependentAndInsuranceCap() {
        // 80tr, 1 người phụ thuộc: bảo hiểm tính trên mức trần 46.800.000 × 10,5% = 4.914.000
        // tính thuế = 80.000.000 − 4.914.000 − 15.500.000 − 6.200.000 = 53.386.000 (bậc 3)
        // thuế = 500.000 + 2.000.000 + 23.386.000 × 20% (4.677.200) = 7.177.200
        // thực lĩnh = 80.000.000 − 4.914.000 − 7.177.200 = 67.908.800
        var r = calc(80_000_000, 0, "22", 1, true);
        assertThat(r.insurance()).isEqualTo(4_914_000);
        assertThat(r.taxableIncome()).isEqualTo(53_386_000);
        assertThat(r.tax()).isEqualTo(7_177_200);
        assertThat(r.net()).isEqualTo(67_908_800);
    }

    @Test
    void bracketFiveForExecutive() {
        // 200tr: bảo hiểm trần 4.914.000; tính thuế 200 − 4,914 − 15,5 = 179.586.000
        // thuế = 500.000 + 2.000.000 + 6.000.000 + 12.000.000 + 79.586.000 × 35% (27.855.100) = 48.355.100
        var r = calc(200_000_000, 0, "22", 0, true);
        assertThat(r.taxableIncome()).isEqualTo(179_586_000);
        assertThat(r.tax()).isEqualTo(48_355_100);
        assertThat(r.net()).isEqualTo(200_000_000 - 4_914_000 - 48_355_100);
    }

    @Test
    void partialMonthAndFourteenUnpaidDaysRule() {
        // 30tr, phụ cấp 2tr, 2 người phụ thuộc, 20/22 công: lương theo công 30tr × 20/22 = 27.272.727,27 → 27.272.727
        // bảo hiểm 3.150.000 (dưới 14 ngày không lương); tính thuế 29.272.727 − 3.150.000 − 15.500.000 − 12.400.000 < 0 → 0
        var r = calc(30_000_000, 2_000_000, "20", 2, true);
        assertThat(r.earned()).isEqualTo(27_272_727);
        assertThat(r.insurance()).isEqualTo(3_150_000);
        assertThat(r.tax()).isZero();
        assertThat(r.net()).isEqualTo(27_272_727 + 2_000_000 - 3_150_000);
        // Chỉ làm 7/22 ngày (15 ngày không hưởng lương ≥ 14): tháng này không đóng bảo hiểm
        var half = calc(20_000_000, 0, "7", 0, true);
        assertThat(half.earned()).isEqualTo(6_363_636);
        assertThat(half.insurance()).isZero();
        assertThat(half.net()).isEqualTo(6_363_636);
        // Công thực không vượt công chuẩn
        assertThat(calc(10_000_000, 0, "25", 0, true).earned()).isEqualTo(10_000_000);
    }

    @Test
    void probationIsNotInsuredGetsEmployerShareAndFlatTax() {
        // Thử việc 9tr đủ công: không trừ bảo hiểm; được trả thêm 9.000.000 × 21,5% = 1.935.000
        // thu nhập 10.935.000 ≥ 5.000.000 → khấu trừ 10% = 1.093.500; thực lĩnh 9.841.500
        var r = calc(9_000_000, 0, "22", 2, false);
        assertThat(r.insurance()).isZero();
        assertThat(r.insuranceAllowance()).isEqualTo(1_935_000);
        assertThat(r.gross()).isEqualTo(10_935_000);
        assertThat(r.tax()).isEqualTo(1_093_500);
        assertThat(r.net()).isEqualTo(9_841_500);
        // Thực tập 4tr: dưới ngưỡng 5tr (kể cả khoản bù 860.000 → 4.860.000) không khấu trừ
        var intern = calc(4_000_000, 0, "22", 0, false);
        assertThat(intern.gross()).isEqualTo(4_860_000);
        assertThat(intern.tax()).isZero();
    }

    @Test
    void bonusIsTaxedAndDeductionComesAfterTaxCappedAtThirtyPercent() {
        // Thưởng 5tr tính thuế; khấu trừ bồi thường 1tr không giảm thu nhập tính thuế
        // thu nhập 25.000.000 − bảo hiểm 2.100.000 − 15.500.000 = 7.400.000 → thuế 370.000
        // còn lại sau thuế 22.530.000; khấu trừ 1.000.000 (dưới 30%) → thực lĩnh 21.530.000
        var r = PayrollCalculator.compute(new PayrollCalculator.Input(20_000_000, 0, STD, STD, 5_000_000, 1_000_000, 0, true,
                TaxMethod.PROGRESSIVE), period());
        assertThat(r.taxableIncome()).isEqualTo(7_400_000);
        assertThat(r.tax()).isEqualTo(370_000);
        assertThat(r.penalty()).isEqualTo(1_000_000);
        assertThat(r.net()).isEqualTo(21_530_000);
        // Khấu trừ 5tr trên lương 10tr: tối đa 30% × (10.000.000 − 1.050.000 − 0) = 2.685.000
        var capped = PayrollCalculator.compute(new PayrollCalculator.Input(10_000_000, 0, STD, STD, 0, 5_000_000, 0, true,
                TaxMethod.PROGRESSIVE), period());
        assertThat(capped.penalty()).isEqualTo(2_685_000);
        assertThat(capped.net()).isEqualTo(6_265_000);
    }
}
