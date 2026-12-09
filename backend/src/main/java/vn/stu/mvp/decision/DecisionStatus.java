package vn.stu.mvp.decision;

/** Chờ duyệt → Đã duyệt (chờ ngày hiệu lực) → Đã áp dụng vào hồ sơ; hoặc Chờ duyệt → Từ chối. */
public enum DecisionStatus {
    PENDING, APPROVED, APPLIED, REJECTED
}
