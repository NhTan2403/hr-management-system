package vn.stu.mvp.profile;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record BankAccountRequest(
        @NotBlank(message = "Tên ngân hàng không được để trống") @Size(max = 100, message = "Tên ngân hàng tối đa 100 ký tự") String bankName,
        @NotBlank(message = "Số tài khoản không được để trống") @Pattern(regexp = "^[0-9]+$", message = "Số tài khoản chỉ gồm chữ số") @Size(max = 30, message = "Số tài khoản tối đa 30 ký tự") String accountNumber,
        @Size(max = 100, message = "Chủ tài khoản tối đa 100 ký tự") String accountHolder,
        @Size(max = 100, message = "Chi nhánh tối đa 100 ký tự") String branch,
        Boolean primary) {
}
