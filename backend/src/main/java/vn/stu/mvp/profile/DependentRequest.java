package vn.stu.mvp.profile;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record DependentRequest(
        @NotBlank(message = "Họ tên không được để trống") @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String fullName,
        @NotBlank(message = "Quan hệ không được để trống") @Size(max = 50, message = "Quan hệ tối đa 50 ký tự") String relationship,
        @Past(message = "Ngày sinh phải là ngày trong quá khứ") LocalDate dateOfBirth,
        @Pattern(regexp = "^[0-9]*$", message = "Số CCCD chỉ gồm chữ số") @Size(max = 20, message = "Số CCCD tối đa 20 ký tự") String idNumber,
        Boolean taxDeduction) {
}
