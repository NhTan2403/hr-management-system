package vn.stu.mvp.permission;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PermissionRequest(
        @NotBlank(message = "Tên quyền không được để trống")
        @Size(max = 100, message = "Tên quyền tối đa 100 ký tự") String name,
        @NotBlank(message = "Đường dẫn API không được để trống")
        @Pattern(regexp = "^/\\S*$", message = "Đường dẫn API phải bắt đầu bằng / và không chứa khoảng trắng")
        @Size(max = 255, message = "Đường dẫn API tối đa 255 ký tự") String apiPath,
        @NotBlank(message = "Phương thức không được để trống")
        @Pattern(regexp = "^(GET|POST|PUT|PATCH|DELETE)$", message = "Phương thức phải là GET, POST, PUT, PATCH hoặc DELETE")
        String method,
        @NotBlank(message = "Nhóm chức năng không được để trống")
        @Size(max = 100, message = "Nhóm chức năng tối đa 100 ký tự") String module) {
}
