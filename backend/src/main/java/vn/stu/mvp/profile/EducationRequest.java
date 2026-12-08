package vn.stu.mvp.profile;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EducationRequest(
        @NotBlank(message = "Tên trường không được để trống") @Size(max = 150, message = "Tên trường tối đa 150 ký tự") String school,
        @Size(max = 100, message = "Chuyên ngành tối đa 100 ký tự") String major,
        @Size(max = 50, message = "Bằng cấp tối đa 50 ký tự") String degree,
        @Min(value = 1950, message = "Năm không hợp lệ") @Max(value = 2100, message = "Năm không hợp lệ") Integer fromYear,
        @Min(value = 1950, message = "Năm không hợp lệ") @Max(value = 2100, message = "Năm không hợp lệ") Integer toYear) {
}
