package vn.stu.mvp.asset;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import vn.stu.mvp.common.Ref;
import vn.stu.mvp.user.User;

public final class AssetDtos {

    private AssetDtos() {
    }

    /** status: AVAILABLE / BROKEN / LOST (ASSIGNED chỉ do cấp phát đặt); bỏ trống = giữ nguyên, tạo mới = AVAILABLE. */
    public record AssetRequest(
            @NotBlank(message = "Vui lòng nhập mã tài sản")
            @Size(max = 30, message = "Mã tài sản tối đa 30 ký tự") String code,
            @NotBlank(message = "Vui lòng nhập tên tài sản")
            @Size(max = 150, message = "Tên tài sản tối đa 150 ký tự") String name,
            @NotBlank(message = "Vui lòng nhập loại tài sản")
            @Size(max = 50, message = "Loại tài sản tối đa 50 ký tự") String category,
            @Size(max = 100, message = "Số serial tối đa 100 ký tự") String serialNo,
            LocalDate purchaseDate,
            @NotNull(message = "Vui lòng nhập nguyên giá (0 nếu không rõ)")
            @Min(value = 0, message = "Nguyên giá không được âm") Long value,
            AssetStatus status,
            @Size(max = 500, message = "Ghi chú tối đa 500 ký tự") String note) {
    }

    public record AssignRequest(
            @NotNull(message = "Vui lòng chọn nhân viên") Long userId,
            @NotNull(message = "Vui lòng chọn ngày cấp") LocalDate assignedDate,
            @Size(max = 500, message = "Ghi chú tối đa 500 ký tự") String note) {
    }

    public record ReturnRequest(
            @NotNull(message = "Vui lòng chọn ngày thu hồi") LocalDate returnedDate,
            @NotNull(message = "Vui lòng chọn tình trạng khi thu hồi") ReturnCondition condition,
            @Size(max = 300, message = "Ghi chú tối đa 300 ký tự") String note) {
    }

    public record Employee(Long id, String employeeCode, String name, String avatar, Ref department) {

        static Employee of(User u) {
            return u == null ? null : new Employee(u.getId(), u.getEmployeeCode(), u.getName(), u.getAvatar(),
                    u.getDepartment() == null ? null : new Ref(u.getDepartment().getId(), u.getDepartment().getName()));
        }
    }

    /** holder, assignedDate: người đang giữ và ngày cấp (khi status = ASSIGNED). */
    public record AssetResponse(Long id, String code, String name, String category, String serialNo, LocalDate purchaseDate,
                                long value, AssetStatus status, String note, Employee holder, LocalDate assignedDate,
                                Instant createdAt) {

        static AssetResponse from(Asset a, AssetAssignment open) {
            return new AssetResponse(a.getId(), a.getCode(), a.getName(), a.getCategory(), a.getSerialNo(), a.getPurchaseDate(),
                    a.getValue(), a.getStatus(), a.getNote(), open == null ? null : Employee.of(open.getUser()),
                    open == null ? null : open.getAssignedDate(), a.getCreatedAt());
        }
    }

    public record AssetRef(Long id, String code, String name, String category, String serialNo, long value) {
    }

    public record AssignmentResponse(Long id, AssetRef asset, Employee employee, LocalDate assignedDate, LocalDate returnedDate,
                                     ReturnCondition returnCondition, String note, Ref assignedBy) {

        static AssignmentResponse from(AssetAssignment x) {
            Asset a = x.getAsset();
            return new AssignmentResponse(x.getId(),
                    new AssetRef(a.getId(), a.getCode(), a.getName(), a.getCategory(), a.getSerialNo(), a.getValue()),
                    Employee.of(x.getUser()), x.getAssignedDate(), x.getReturnedDate(), x.getReturnCondition(), x.getNote(),
                    x.getAssignedBy() == null ? null : new Ref(x.getAssignedBy().getId(), x.getAssignedBy().getName()));
        }
    }

    /** Số tài sản theo tình trạng, tổng nguyên giá, các loại đã dùng (gợi ý khi nhập). */
    public record Summary(long total, Map<AssetStatus, Long> byStatus, long totalValue, long assignedValue, List<String> categories) {
    }
}
