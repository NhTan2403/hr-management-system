package vn.stu.mvp.employee;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record EmployeeRequest(
        @NotBlank(message = "Mã nhân viên không được để trống") @Size(max = 20, message = "Mã nhân viên tối đa 20 ký tự") String employeeCode,
        @NotBlank(message = "Họ tên không được để trống") @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String fullName,
        @NotBlank(message = "Email không được để trống") @Email(message = "Email không đúng định dạng")
        @Size(max = 100, message = "Email tối đa 100 ký tự") String email,
        @NotBlank(message = "Phòng ban không được để trống") @Size(max = 100, message = "Phòng ban tối đa 100 ký tự") String department,
        @Size(max = 100, message = "Vị trí tối đa 100 ký tự") String position,
        LocalDate hireDate) {
}
