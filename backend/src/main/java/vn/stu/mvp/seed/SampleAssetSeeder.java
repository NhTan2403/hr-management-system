package vn.stu.mvp.seed;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import vn.stu.mvp.asset.Asset;
import vn.stu.mvp.asset.AssetAssignment;
import vn.stu.mvp.asset.AssetAssignmentRepository;
import vn.stu.mvp.asset.AssetRepository;
import vn.stu.mvp.asset.AssetStatus;
import vn.stu.mvp.asset.ReturnCondition;
import vn.stu.mvp.contract.ContractService;
import vn.stu.mvp.user.EmployeeStatus;
import vn.stu.mvp.user.User;
import vn.stu.mvp.user.UserRepository;

/**
 * Tài sản mẫu: laptop, màn hình, điện thoại, thẻ ra vào; phần lớn đang cấp cho nhân viên mẫu, có lịch sử thu hồi,
 * một máy hỏng, một thẻ mất, vài tài sản trong kho. Chỉ thêm khi bảng còn trống.
 */
@Component
public class SampleAssetSeeder {

    private static final Logger log = LoggerFactory.getLogger(SampleAssetSeeder.class);

    private final AssetRepository assets;
    private final AssetAssignmentRepository assignments;
    private final UserRepository users;

    public SampleAssetSeeder(AssetRepository assets, AssetAssignmentRepository assignments, UserRepository users) {
        this.assets = assets;
        this.assignments = assignments;
        this.users = users;
    }

    @Transactional
    public void seed() {
        Map<String, User> p = new HashMap<>();
        users.findAll().stream().filter(u -> u.getEmail().endsWith("@saomai.vn") && u.getEmployeeCode() != null)
                .forEach(u -> p.put(u.getEmployeeCode(), u));
        if (p.isEmpty()) return;
        // Mã tài sản mẫu đã có: đã chạy rồi, hoặc trùng tài sản thật → bỏ qua cả gói
        List<String> taken = CODES.stream().filter(assets::existsByCodeIgnoreCase).toList();
        if (!taken.isEmpty()) {
            if (taken.size() < CODES.size()) log.warn("Bỏ qua gói tài sản mẫu vì trùng mã tài sản đang có: {}", String.join(", ", taken));
            return;
        }
        User hr = p.get("NV002");
        LocalDate today = ContractService.today();
        LocalDate bought = today.minusMonths(18).withDayOfMonth(10);
        LocalDate newer = today.minusMonths(4).withDayOfMonth(5);

        Asset lt1 = asset("LT-001", "Laptop Dell Latitude 5440", "Laptop", "DL5440-7H2K9", bought, 24_500_000);
        Asset lt2 = asset("LT-002", "Laptop Dell Latitude 5440", "Laptop", "DL5440-7H2M1", bought, 24_500_000);
        Asset lt3 = asset("LT-003", "Laptop Lenovo ThinkPad E14", "Laptop", "TPE14-PF4X0Q", bought, 19_800_000);
        Asset lt4 = asset("LT-004", "Laptop Lenovo ThinkPad E14", "Laptop", "TPE14-PF4X1R", bought, 19_800_000);
        Asset lt5 = asset("LT-005", "MacBook Air M3 13 inch", "Laptop", "C02M3AIR5821", newer, 27_990_000);
        Asset lt6 = asset("LT-006", "Laptop HP ProBook 440 G10", "Laptop", "5CD3218KQ7", newer, 18_500_000);
        Asset mh1 = asset("MH-001", "Màn hình Dell P2423 24 inch", "Màn hình", "CN-0P2423-01", bought, 4_600_000);
        Asset mh2 = asset("MH-002", "Màn hình Dell P2423 24 inch", "Màn hình", "CN-0P2423-02", bought, 4_600_000);
        Asset dt1 = asset("DT-001", "Điện thoại Samsung Galaxy A55", "Điện thoại", "R58W40ABC12", newer, 9_490_000);
        Asset dt2 = asset("DT-002", "Điện thoại Samsung Galaxy A55", "Điện thoại", "R58W40ABC13", newer, 9_490_000);
        Asset th1 = asset("TH-001", "Thẻ ra vào tòa nhà", "Thẻ", "CARD-10021", bought, 150_000);
        Asset th2 = asset("TH-002", "Thẻ ra vào tòa nhà", "Thẻ", "CARD-10022", bought, 150_000);
        Asset th3 = asset("TH-003", "Thẻ ra vào tòa nhà", "Thẻ", "CARD-10023", bought, 150_000);

        give(lt1, p.get("NV019"), bought.plusDays(5), null, null, "Kèm sạc và túi chống sốc", hr);
        give(lt2, p.get("NV020"), bought.plusDays(5), null, null, null, hr);
        give(lt3, p.get("NV014"), bought.plusDays(7), null, null, null, hr);
        // LT-004: người cũ trả máy tốt, cấp lại cho người khác
        give(lt4, p.get("NV015"), bought.plusDays(7), today.minusMonths(6), ReturnCondition.GOOD, null, hr);
        give(lt4, p.get("NV023"), today.minusMonths(6).plusDays(3), null, null, "Máy đã cài lại hệ điều hành", hr);
        give(lt5, p.get("NV006"), newer.plusDays(2), null, null, null, hr);
        // LT-006 trả về bị hỏng
        give(lt6, p.get("NV008"), newer.plusDays(2), today.minusDays(20), ReturnCondition.BROKEN, "Rơi vỡ bản lề màn hình", hr);
        give(mh1, p.get("NV019"), bought.plusDays(5), null, null, null, hr);
        give(dt1, p.get("NV014"), newer.plusDays(3), null, null, "Điện thoại công việc cho nhân viên kinh doanh", hr);
        give(th1, p.get("NV019"), bought.plusDays(5), null, null, null, hr);
        give(th2, p.get("NV026"), bought.plusDays(20), today.minusMonths(2), ReturnCondition.LOST, "Báo mất thẻ", hr);
        // MH-002, DT-002, TH-003 trong kho
        log.info("Đã thêm {} tài sản mẫu", CODES.size());
    }

    static final List<String> CODES = List.of("LT-001", "LT-002", "LT-003", "LT-004", "LT-005", "LT-006", "MH-001", "MH-002",
            "DT-001", "DT-002", "TH-001", "TH-002", "TH-003");

    private Asset asset(String code, String name, String category, String serial, LocalDate purchase, long value) {
        Asset a = new Asset();
        a.setCode(code);
        a.setName(name);
        a.setCategory(category);
        a.setSerialNo(serial);
        a.setPurchaseDate(purchase);
        a.setValue(value);
        a.setStatus(AssetStatus.AVAILABLE);
        return assets.save(a);
    }

    /** Cấp (và thu hồi nếu có ngày trả). Bỏ qua người không có, đã nghỉ việc, hoặc ngày cấp trước ngày vào làm. */
    private void give(Asset a, User u, LocalDate from, LocalDate to, ReturnCondition condition, String note, User by) {
        if (u == null || a.getStatus() != AssetStatus.AVAILABLE) return;
        if (to == null && u.getStatus() == EmployeeStatus.RESIGNED) return;
        if (u.getStartDate() != null && from.isBefore(u.getStartDate())) from = u.getStartDate();
        if (to != null && !to.isAfter(from)) return;
        AssetAssignment x = new AssetAssignment();
        x.setAsset(a);
        x.setUser(u);
        x.setAssignedDate(from);
        x.setReturnedDate(to);
        x.setReturnCondition(condition);
        x.setNote(note);
        x.setAssignedBy(by);
        assignments.save(x);
        a.setStatus(to == null ? AssetStatus.ASSIGNED : condition.toStatus());
        assets.save(a);
    }
}
