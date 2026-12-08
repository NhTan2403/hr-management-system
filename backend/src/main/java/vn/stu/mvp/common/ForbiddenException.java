package vn.stu.mvp.common;

/** Đã đăng nhập, có quyền gọi API nhưng không được thao tác trên dữ liệu này (ngoài phạm vi). Trả 403. */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) { super(message); }
}
