package vn.stu.mvp.position;

import java.time.Instant;
import vn.stu.mvp.common.Ref;

public record PositionResponse(Long id, String code, String name, String description, Long minSalary,
                               Long maxSalary, Ref department, long employeeCount, Instant createdAt,
                               Instant updatedAt) {

    public static PositionResponse from(Position p, long employeeCount) {
        return new PositionResponse(p.getId(), p.getCode(), p.getName(), p.getDescription(), p.getMinSalary(),
                p.getMaxSalary(),
                p.getDepartment() == null ? null : new Ref(p.getDepartment().getId(), p.getDepartment().getName()),
                employeeCount, p.getCreatedAt(), p.getUpdatedAt());
    }
}
