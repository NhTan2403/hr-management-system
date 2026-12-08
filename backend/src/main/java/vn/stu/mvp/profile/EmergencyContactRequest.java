package vn.stu.mvp.profile;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record EmergencyContactRequest(
        @NotBlank(message = "Họ tên không được để trống") @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String fullName,
        @Size(max = 50, message = "Quan hệ tối đa 50 ký tự") String relationship,
        @NotBlank(message = "Số điện thoại không được để trống") @Pattern(regexp = "^[0-9+ .()-]+$", message = "Số điện thoại chỉ gồm số và các ký tự + . ( ) -") @Size(max = 20, message = "Số điện thoại tối đa 20 ký tự") String phone,
        @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự") String address) {
}
