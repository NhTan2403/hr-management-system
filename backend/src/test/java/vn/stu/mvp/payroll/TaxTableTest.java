package vn.stu.mvp.payroll;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/**
 * Thuế TNCN lũy tiến từng phần theo tháng, biểu 5 bậc mặc định (5% / 10% / 20% / 30% / 35%,
 * mốc 10 / 30 / 60 / 100 triệu). Mỗi ví dụ tính tay ghi ngay cạnh.
 */
class TaxTableTest {

    static final TaxTable FIVE = TaxTable.parse("10000000:0.05,30000000:0.10,60000000:0.20,100000000:0.30,:0.35");

    @Test
    void zeroOrNegativeIncomeHasNoTax() {
        assertThat(FIVE.tax(0)).isZero();
        assertThat(FIVE.tax(-2_000_000)).isZero();
    }

    @Test
    void handComputedExamplesForEachBracket() {
        // Bậc 1: 8.000.000 × 5% = 400.000
        assertThat(FIVE.tax(8_000_000)).isEqualTo(400_000);
        // Hết bậc 1: 10.000.000 × 5% = 500.000
        assertThat(FIVE.tax(10_000_000)).isEqualTo(500_000);
        // Bậc 2: 10tr × 5% + 15tr × 10% = 500.000 + 1.500.000 = 2.000.000
        assertThat(FIVE.tax(25_000_000)).isEqualTo(2_000_000);
        // Bậc 3: 500.000 + 20tr × 10% + 15tr × 20% = 500.000 + 2.000.000 + 3.000.000 = 5.500.000
        assertThat(FIVE.tax(45_000_000)).isEqualTo(5_500_000);
        // Bậc 4: 500.000 + 2.000.000 + 30tr × 20% + 20tr × 30% = 500.000 + 2.000.000 + 6.000.000 + 6.000.000 = 14.500.000
        assertThat(FIVE.tax(80_000_000)).isEqualTo(14_500_000);
        // Bậc 5: 500.000 + 2.000.000 + 6.000.000 + 40tr × 30% + 50tr × 35% = 20.500.000 + 17.500.000 = 38.000.000
        assertThat(FIVE.tax(150_000_000)).isEqualTo(38_000_000);
        // Lẻ đồng làm tròn: 1.234.567 × 5% = 61.728,35 → 61.728
        assertThat(FIVE.tax(1_234_567)).isEqualTo(61_728);
    }

    @Test
    void rejectsMalformedTables() {
        assertThatThrownBy(() -> TaxTable.parse("")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TaxTable.parse("10000000:0.05,5000000:0.10,:0.2")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TaxTable.parse("10000000:0.05,30000000:0.10")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TaxTable.parse(":0.05,30000000:0.10")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> TaxTable.parse("10000000:1.5,:0.2")).isInstanceOf(IllegalArgumentException.class);
    }
}
