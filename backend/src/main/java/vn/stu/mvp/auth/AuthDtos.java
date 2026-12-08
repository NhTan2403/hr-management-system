package vn.stu.mvp.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.time.LocalDate;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import vn.stu.mvp.user.Gender;
import vn.stu.mvp.user.MaritalStatus;
import vn.stu.mvp.user.UserResponse;

/** Các DTO của nhóm API xác thực. */
public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "Email không được để trống") @Email(message = "Email không đúng định dạng") String email,
            @NotBlank(message = "Mật khẩu không được để trống") String password) {
    }

    public record RefreshRequest(@NotBlank(message = "Thiếu refresh token") String refreshToken) {
    }

    /** refreshToken có thể vắng mặt: đăng xuất khi phiên đã mất vẫn coi là thành công. */
    public record LogoutRequest(String refreshToken) {
    }

    public record TokenResponse(String accessToken, String refreshToken, long expiresIn) {
    }

    /** Nhân viên tự sửa thông tin cá nhân. Công việc và lương chỉ Phòng nhân sự sửa. */
    public record ProfileRequest(
            @NotBlank(message = "Họ tên không được để trống")
            @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String name,
            Gender gender,
            @Past(message = "Ngày sinh phải là ngày trong quá khứ") LocalDate dateOfBirth,
            @Pattern(regexp = "^[0-9+ .()-]*$", message = "Số điện thoại chỉ gồm số và các ký tự + . ( ) -")
            @Size(max = 20, message = "Số điện thoại tối đa 20 ký tự") String phone,
            @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự") String address,
            @Size(max = 255, message = "Đường dẫn ảnh tối đa 255 ký tự") String avatar,
            MaritalStatus maritalStatus,
            @Pattern(regexp = "^[0-9]*$", message = "Số CCCD chỉ gồm chữ số")
            @Size(max = 20, message = "Số CCCD tối đa 20 ký tự") String idNumber,
            LocalDate idIssueDate,
            @Size(max = 100, message = "Nơi cấp tối đa 100 ký tự") String idIssuePlace,
            @Pattern(regexp = "^[0-9-]*$", message = "Mã số thuế chỉ gồm chữ số và dấu gạch ngang")
            @Size(max = 20, message = "Mã số thuế tối đa 20 ký tự") String taxCode,
            @Size(max = 20, message = "Số sổ BHXH tối đa 20 ký tự") String socialInsuranceNo) {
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
