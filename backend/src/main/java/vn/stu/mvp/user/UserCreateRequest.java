package vn.stu.mvp.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record UserCreateRequest(
        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String name,
        @NotBlank(message = "Email không được để trống") @Email(message = "Email không đúng định dạng")
        @Size(max = 255, message = "Email tối đa 255 ký tự") String email,
        @NotBlank(message = "Mật khẩu không được để trống")
        @Size(min = 8, max = 72, message = "Mật khẩu phải từ 8 đến 72 ký tự") String password,
        @Min(value = 0, message = "Tuổi không hợp lệ") @Max(value = 150, message = "Tuổi không hợp lệ") Integer age,
        Gender gender,
        @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự") String address,
        @Size(max = 255, message = "Đường dẫn ảnh tối đa 255 ký tự") String avatar,
        Long companyId,
        List<Long> roleIds) {
}
