package vn.stu.mvp.common;

import java.util.List;
import org.springframework.data.domain.Page;

/** Dạng trả về chung cho mọi danh sách có phân trang. `page` tính từ 1. */
public record PageResponse<T>(Meta meta, List<T> result) {

    public record Meta(int page, int pageSize, int pages, long total) {
    }

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                new Meta(page.getNumber() + 1, page.getSize(), page.getTotalPages(), page.getTotalElements()),
                page.getContent());
    }
}
