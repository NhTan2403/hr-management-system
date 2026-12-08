package vn.stu.mvp.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "Mật khẩu tạm không được để trống")
        @Size(min = 8, max = 72, message = "Mật khẩu tạm phải từ 8 đến 72 ký tự") String password) {
}
