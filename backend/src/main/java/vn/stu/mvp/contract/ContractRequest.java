package vn.stu.mvp.contract;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Tạo / sửa hợp đồng (chỉ sửa được khi còn Nháp). Bỏ trống số hợp đồng thì hệ thống tự cấp. */
public record ContractRequest(
        @Pattern(regexp = "^[A-Za-z0-9/_.-]*$", message = "Số hợp đồng chỉ gồm chữ không dấu, số và các ký tự / _ . -")
        @Size(max = 30, message = "Số hợp đồng tối đa 30 ký tự") String contractNo,
        @NotNull(message = "Vui lòng chọn nhân viên") Long userId,
        @NotNull(message = "Vui lòng chọn loại hợp đồng") ContractType type,
        Long positionId,
        @NotNull(message = "Vui lòng nhập ngày hiệu lực") LocalDate startDate,
        LocalDate endDate,
        @NotNull(message = "Vui lòng nhập lương hợp đồng") @Min(value = 0, message = "Lương không được âm") Long salary,
        @Min(value = 0, message = "Phụ cấp không được âm") Long allowance,
        LocalDate signedDate,
        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự") String note) {
}
