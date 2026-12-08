package vn.stu.mvp.department;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record DepartmentRequest(
        @NotBlank(message = "Mã phòng ban không được để trống")
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Mã phòng ban chỉ gồm chữ không dấu, số, gạch ngang, gạch dưới")
        @Size(max = 20, message = "Mã phòng ban tối đa 20 ký tự") String code,
        @NotBlank(message = "Tên phòng ban không được để trống")
        @Size(max = 100, message = "Tên phòng ban tối đa 100 ký tự") String name,
        @Size(max = 500, message = "Mô tả tối đa 500 ký tự") String description,
        Long parentId,
        Long managerId,
        Long companyId) {
}
