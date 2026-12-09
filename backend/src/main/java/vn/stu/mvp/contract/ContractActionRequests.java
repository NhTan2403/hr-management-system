package vn.stu.mvp.contract;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Body của các thao tác chuyển trạng thái hợp đồng. */
public final class ContractActionRequests {

    private ContractActionRequests() {
    }

    /** Kích hoạt (ký): ngày ký bỏ trống thì lấy ngày ký đã nhập, nếu chưa có thì lấy hôm nay. */
    public record Activate(LocalDate signedDate) {
    }

    /** Chấm dứt sớm. */
    public record Terminate(
            @NotNull(message = "Vui lòng nhập ngày chấm dứt") LocalDate date,
            @NotBlank(message = "Vui lòng nhập lý do chấm dứt")
            @Size(max = 300, message = "Lý do tối đa 300 ký tự") String reason) {
    }
}
