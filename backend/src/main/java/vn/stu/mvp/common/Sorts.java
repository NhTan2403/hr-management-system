package vn.stu.mvp.common;

import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class Sorts {

    private Sorts() {
    }

    /**
     * Chỉ cho sắp xếp theo các trường đã liệt kê. Nếu không chặn, người gọi có thể sắp xếp
     * theo trường nhạy cảm (ví dụ mật khẩu đã băm) để dò dữ liệu, hoặc gây lỗi 500 bằng tên trường sai.
     */
    public static Pageable only(Pageable pageable, Set<String> allowed) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                throw new BadRequestException("Không sắp xếp được theo trường " + order.getProperty());
            }
        }
        return pageable;
    }
}
