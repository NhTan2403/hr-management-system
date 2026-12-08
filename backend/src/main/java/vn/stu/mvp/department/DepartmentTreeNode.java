package vn.stu.mvp.department;

import java.util.ArrayList;
import java.util.List;

/** Một nút của sơ đồ tổ chức. */
public record DepartmentTreeNode(Long id, String code, String name, Manager manager, long employeeCount,
                                 List<DepartmentTreeNode> children) {

    public record Manager(Long id, String name, String avatar, String position) {
    }

    static DepartmentTreeNode of(Department d, long employeeCount) {
        Manager manager = d.getManager() == null ? null : new Manager(d.getManager().getId(), d.getManager().getName(),
                d.getManager().getAvatar(),
                d.getManager().getPosition() == null ? null : d.getManager().getPosition().getName());
        return new DepartmentTreeNode(d.getId(), d.getCode(), d.getName(), manager, employeeCount, new ArrayList<>());
    }
}
