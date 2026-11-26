package vn.stu.mvp.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import vn.stu.mvp.user.Gender;
import vn.stu.mvp.user.UserResponse;

/** Các DTO của nhóm API xác thực. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "Email không được để trống") @Email(message = "Email không đúng định dạng") String email,
            @NotBlank(message = "Mật khẩu không được để trống") String password) {
    }

    public record RegisterRequest(
            @NotBlank(message = "Họ tên không được để trống")
            @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String name,
            @NotBlank(message = "Email không được để trống") @Email(message = "Email không đúng định dạng")
            @Size(max = 255, message = "Email tối đa 255 ký tự") String email,
            @NotBlank(message = "Mật khẩu không được để trống")
            @Size(min = 8, max = 72, message = "Mật khẩu phải từ 8 đến 72 ký tự") String password) {
    }

    public record RefreshRequest(@NotBlank(message = "Thiếu refresh token") String refreshToken) {
    }

    /** refreshToken có thể vắng mặt: đăng xuất khi phiên đã mất vẫn coi là thành công. */
    public record LogoutRequest(String refreshToken) {
    }

    public record TokenResponse(String accessToken, String refreshToken, long expiresIn) {
    }

    public record ProfileRequest(
            @NotBlank(message = "Họ tên không được để trống")
            @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String name,
            @Min(value = 0, message = "Tuổi không hợp lệ") @Max(value = 150, message = "Tuổi không hợp lệ") Integer age,
            Gender gender,
            @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự") String address,
            @Size(max = 255, message = "Đường dẫn ảnh tối đa 255 ký tự") String avatar) {
    }

    public record ChangePasswordRequest(
            @NotBlank(message = "Mật khẩu hiện tại không được để trống") String currentPassword,
            @NotBlank(message = "Mật khẩu mới không được để trống")
            @Size(min = 8, max = 72, message = "Mật khẩu mới phải từ 8 đến 72 ký tự") String newPassword) {
    }

    public record GrantedPermission(String method, String apiPath) {
    }

    /** Thông tin người đang đăng nhập kèm quyền, để giao diện ẩn/hiện chức năng. */
    public record MeResponse(UserResponse user, boolean superAdmin, List<GrantedPermission> permissions) {
    }
}
