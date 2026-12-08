package vn.stu.mvp.user;

import java.time.LocalDate;

/** Các trường hồ sơ dùng chung cho tạo và sửa nhân viên. */
public interface UserProfileFields {
    String name();
    String employeeCode();
    Gender gender();
    LocalDate dateOfBirth();
    String phone();
    String address();
    String avatar();
    MaritalStatus maritalStatus();
    String idNumber();
    LocalDate idIssueDate();
    String idIssuePlace();
    Long companyId();
    Long departmentId();
    Long positionId();
    Long managerId();
    EmploymentType employmentType();
    LocalDate startDate();
    LocalDate officialDate();
    Long baseSalary();
    Long allowance();
    String taxCode();
    String socialInsuranceNo();
    java.util.List<Long> roleIds();
}
