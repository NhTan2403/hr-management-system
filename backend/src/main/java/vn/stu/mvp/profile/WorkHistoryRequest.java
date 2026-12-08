package vn.stu.mvp.profile;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record WorkHistoryRequest(
        @NotBlank(message = "Tên công ty không được để trống") @Size(max = 150, message = "Tên công ty tối đa 150 ký tự") String companyName,
        @Size(max = 100, message = "Vị trí tối đa 100 ký tự") String position,
        LocalDate fromDate,
        LocalDate toDate,
        @Size(max = 500, message = "Mô tả tối đa 500 ký tự") String description) {
}
