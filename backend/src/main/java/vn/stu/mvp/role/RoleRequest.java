package vn.stu.mvp.role;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record RoleRequest(
        @NotBlank(message = "Tên vai trò không được để trống")
        @Pattern(regexp = "^[A-Za-z][A-Za-z0-9_]*$", message = "Tên vai trò chỉ gồm chữ không dấu, số và dấu gạch dưới")
        @Size(max = 100, message = "Tên vai trò tối đa 100 ký tự") String name,
        @Size(max = 255, message = "Mô tả tối đa 255 ký tự") String description,
        List<Long> permissionIds) {
}
