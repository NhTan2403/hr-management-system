package vn.stu.mvp.company;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CompanyRequest(
        @NotBlank(message = "Tên công ty không được để trống")
        @Size(max = 255, message = "Tên công ty tối đa 255 ký tự") String name,
        @Size(max = 5000, message = "Mô tả tối đa 5000 ký tự") String description,
        @Size(max = 255, message = "Địa chỉ tối đa 255 ký tự") String address,
        @Size(max = 255, message = "Đường dẫn logo tối đa 255 ký tự") String logo) {
}
