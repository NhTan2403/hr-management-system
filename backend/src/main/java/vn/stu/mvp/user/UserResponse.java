package vn.stu.mvp.user;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import vn.stu.mvp.common.Ref;

/**
 * Hồ sơ nhân viên. Mật khẩu không bao giờ có ở đây.
 * Lương (baseSalary, allowance) chỉ trả cho Phòng nhân sự / Quản trị viên và chính chủ; người khác nhận null.
 */
public record UserResponse(Long id, String employeeCode, String name, String email, String avatar, String phone,
                           Gender gender, LocalDate dateOfBirth, String address, MaritalStatus maritalStatus,
                           String idNumber, LocalDate idIssueDate, String idIssuePlace,
                           Ref company, Ref department, Ref position, Ref manager, Ref shift,
                           EmploymentType employmentType, LocalDate startDate, LocalDate officialDate,
                           Long baseSalary, Long allowance, String taxCode, String socialInsuranceNo,
                           long dependentsCount, EmployeeStatus status, LocalDate resignDate, String resignReason,
                           List<Ref> roles, boolean mustChangePassword, boolean contractManaged,
                           Instant createdAt, Instant updatedAt) {

    public static UserResponse from(User u) {
        return from(u, 0, true, false);
    }

    public static UserResponse from(User u, long dependentsCount, boolean showSalary) {
        return from(u, dependentsCount, showSalary, false);
    }

    /** contractManaged: lương, phụ cấp, vị trí đang lấy theo hợp đồng (không sửa tay trên hồ sơ). */
    public static UserResponse from(User u, long dependentsCount, boolean showSalary, boolean contractManaged) {
        List<Ref> roles = u.getRoles().stream()
                .map(r -> new Ref(r.getId(), r.getName()))
                .sorted(Comparator.comparing(Ref::id))
                .toList();
        return new UserResponse(u.getId(), u.getEmployeeCode(), u.getName(), u.getEmail(), u.getAvatar(), u.getPhone(),
                u.getGender(), u.getDateOfBirth(), u.getAddress(), u.getMaritalStatus(),
                u.getIdNumber(), u.getIdIssueDate(), u.getIdIssuePlace(),
                ref(u.getCompany() == null ? null : u.getCompany().getId(), u.getCompany() == null ? null : u.getCompany().getName()),
                ref(u.getDepartment() == null ? null : u.getDepartment().getId(), u.getDepartment() == null ? null : u.getDepartment().getName()),
                ref(u.getPosition() == null ? null : u.getPosition().getId(), u.getPosition() == null ? null : u.getPosition().getName()),
                ref(u.getManager() == null ? null : u.getManager().getId(), u.getManager() == null ? null : u.getManager().getName()),
                ref(u.getShift() == null ? null : u.getShift().getId(), u.getShift() == null ? null : u.getShift().getName()),
                u.getEmploymentType(), u.getStartDate(), u.getOfficialDate(),
                showSalary ? u.getBaseSalary() : null, showSalary ? u.getAllowance() : null,
                u.getTaxCode(), u.getSocialInsuranceNo(), dependentsCount,
                u.getStatus(), u.getResignDate(), u.getResignReason(),
                roles, u.isMustChangePassword(), contractManaged, u.getCreatedAt(), u.getUpdatedAt());
    }

    private static Ref ref(Long id, String name) {
        return id == null ? null : new Ref(id, name);
    }
}
