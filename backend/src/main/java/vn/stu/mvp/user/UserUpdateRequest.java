package vn.stu.mvp.user;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Không đổi được email và mật khẩu qua đây. */
public record UserUpdateRequest(
        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String name,
        @Min(value = 0, message = "Tuổi không hợp lệ") @Max(value = 150, message = "Tuổi không hợp lệ") Integer age,
        Gender gender,
        @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự") String address,
        @Size(max = 255, message = "Đường dẫn ảnh tối đa 255 ký tự") String avatar,
        Long companyId,
        List<Long> roleIds) {
}
