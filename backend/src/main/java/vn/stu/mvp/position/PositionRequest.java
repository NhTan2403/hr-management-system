package vn.stu.mvp.position;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PositionRequest(
        @NotBlank(message = "Mã vị trí không được để trống")
        @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "Mã vị trí chỉ gồm chữ không dấu, số, gạch ngang, gạch dưới")
        @Size(max = 20, message = "Mã vị trí tối đa 20 ký tự") String code,
        @NotBlank(message = "Tên vị trí không được để trống")
        @Size(max = 100, message = "Tên vị trí tối đa 100 ký tự") String name,
        @Size(max = 5000, message = "Mô tả tối đa 5000 ký tự") String description,
        @Min(value = 0, message = "Lương tối thiểu không được âm") Long minSalary,
        @Min(value = 0, message = "Lương tối đa không được âm") Long maxSalary,
        Long departmentId) {
}
