package vn.stu.mvp.payroll;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Biểu thuế thu nhập cá nhân lũy tiến từng phần theo tháng. Chuỗi cấu hình dạng
 * "10000000:0.05,30000000:0.10,...,:0.35" — mỗi bậc là "mức trên:thuế suất", bậc cuối không có mức trên.
 */
public final class TaxTable {

    public record Bracket(Long upTo, BigDecimal rate) {
    }

    private final List<Bracket> brackets;
    private final String text;

    private TaxTable(List<Bracket> brackets, String text) {
        this.brackets = brackets;
        this.text = text;
    }

    public static TaxTable parse(String text) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException("Biểu thuế trống");
        List<Bracket> list = new ArrayList<>();
        long previous = 0;
        String[] parts = text.trim().split(",");
        for (int i = 0; i < parts.length; i++) {
            String[] kv = parts[i].trim().split(":");
            if (kv.length != 2) throw new IllegalArgumentException("Bậc thuế sai định dạng: " + parts[i]);
            Long upTo = kv[0].isBlank() ? null : Long.parseLong(kv[0].trim());
            BigDecimal rate = new BigDecimal(kv[1].trim());
            boolean last = i == parts.length - 1;
            if (last != (upTo == null)) throw new IllegalArgumentException("Chỉ bậc cuối được để trống mức trên");
            if (upTo != null && upTo <= previous) throw new IllegalArgumentException("Mức trên của các bậc phải tăng dần");
            if (rate.signum() < 0 || rate.compareTo(BigDecimal.ONE) > 0) throw new IllegalArgumentException("Thuế suất phải từ 0 đến 1");
            if (upTo != null) previous = upTo;
            list.add(new Bracket(upTo, rate));
        }
        return new TaxTable(List.copyOf(list), text.trim());
    }

    /** Thuế của thu nhập tính thuế (đồng), làm tròn tới đồng. Thu nhập ≤ 0 thì thuế 0. */
    public long tax(long taxableIncome) {
        if (taxableIncome <= 0) return 0;
        BigDecimal total = BigDecimal.ZERO;
        long lower = 0;
        for (Bracket b : brackets) {
            long upper = b.upTo() == null ? Long.MAX_VALUE : b.upTo();
            long part = Math.min(taxableIncome, upper) - lower;
            if (part <= 0) break;
            total = total.add(b.rate().multiply(BigDecimal.valueOf(part)));
            lower = upper;
        }
        return total.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    public List<Bracket> brackets() {
        return brackets;
    }

    /** Chuỗi gốc (lưu vào kỳ lương). */
    public String text() {
        return text;
    }
}
