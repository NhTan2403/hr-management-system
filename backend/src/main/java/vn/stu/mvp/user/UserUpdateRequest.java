package vn.stu.mvp.user;


import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

/** Sửa hồ sơ nhân viên. Không đổi được email và mật khẩu qua đây. */
public record UserUpdateRequest(
        @NotBlank(message = "Họ tên không được để trống")
        @Size(max = 100, message = "Họ tên tối đa 100 ký tự") String name,
        @Pattern(regexp = "^[A-Za-z0-9_-]*$", message = "Mã nhân viên chỉ gồm chữ không dấu, số, gạch ngang, gạch dưới")
        @Size(max = 20, message = "Mã nhân viên tối đa 20 ký tự") String employeeCode,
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
        Long companyId,
        Long departmentId,
        Long positionId,
        Long managerId,
        Long shiftId,
        EmploymentType employmentType,
        LocalDate startDate,
        LocalDate officialDate,
        @Min(value = 0, message = "Lương không được âm") Long baseSalary,
        @Min(value = 0, message = "Phụ cấp không được âm") Long allowance,
        @Pattern(regexp = "^[0-9-]*$", message = "Mã số thuế chỉ gồm chữ số và dấu gạch ngang")
        @Size(max = 20, message = "Mã số thuế tối đa 20 ký tự") String taxCode,
        @Size(max = 20, message = "Số sổ BHXH tối đa 20 ký tự") String socialInsuranceNo,
        List<Long> roleIds) implements UserProfileFields {
}
