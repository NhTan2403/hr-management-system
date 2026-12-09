package vn.stu.mvp.contract;

/** Nháp → Hiệu lực → Hết hạn (tự động khi qua ngày hết hạn) hoặc Chấm dứt (chấm dứt sớm). */
public enum ContractStatus {
    DRAFT, ACTIVE, EXPIRED, TERMINATED
}
