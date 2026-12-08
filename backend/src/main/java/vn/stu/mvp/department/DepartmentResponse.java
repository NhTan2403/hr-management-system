package vn.stu.mvp.department;

import java.time.Instant;
import vn.stu.mvp.common.Ref;

public record DepartmentResponse(Long id, String code, String name, String description, Ref parent,
                                 Ref manager, Ref company, long employeeCount, Instant createdAt, Instant updatedAt) {

    public static DepartmentResponse from(Department d, long employeeCount) {
        return new DepartmentResponse(d.getId(), d.getCode(), d.getName(), d.getDescription(),
                d.getParent() == null ? null : new Ref(d.getParent().getId(), d.getParent().getName()),
                d.getManager() == null ? null : new Ref(d.getManager().getId(), d.getManager().getName()),
                d.getCompany() == null ? null : new Ref(d.getCompany().getId(), d.getCompany().getName()),
                employeeCount, d.getCreatedAt(), d.getUpdatedAt());
    }
}
