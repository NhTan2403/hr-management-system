package vn.stu.mvp.profile;

import vn.stu.mvp.user.User;

/** Một dòng trong bảng con của hồ sơ nhân viên (ngân hàng, học vấn…). */
public interface ProfileItem {
    Long getId();
    User getUser();
    void setUser(User user);
}
