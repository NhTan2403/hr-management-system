package vn.stu.mvp.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Danh mục quyền mặc định và vai trò nào được cấp sẵn. SUPER_ADMIN luôn có toàn quyền nên không liệt kê.
 * Quyền mới thêm vào đây sẽ được tạo khi khởi động và cấp cho các vai trò mặc định đã có
 * (kể cả trên cơ sở dữ liệu đang chạy), nhưng không đụng tới quyền mà quản trị viên đã chỉnh tay.
 */
final class PermissionCatalog {

    static final String HR = "HR";
    static final String MANAGER = "MANAGER";
    static final String USER = "USER";

    record Entry(String name, String apiPath, String method, String module, Set<String> roles) {
    }

    private PermissionCatalog() {
    }

    static List<Entry> all() {
        List<Entry> list = new ArrayList<>();
        // Hồ sơ nhân sự (kèm tài khoản)
        list.add(new Entry("Xem danh sách nhân sự", "/api/users", "GET", "USER", Set.of(HR, MANAGER)));
        list.add(new Entry("Xem hồ sơ nhân sự", "/api/users/{id}", "GET", "USER", Set.of(HR, MANAGER)));
        list.add(new Entry("Thêm nhân sự", "/api/users", "POST", "USER", Set.of(HR)));
        list.add(new Entry("Sửa hồ sơ nhân sự", "/api/users/{id}", "PUT", "USER", Set.of(HR)));
        list.add(new Entry("Xóa tài khoản", "/api/users/{id}", "DELETE", "USER", Set.of()));
        list.add(new Entry("Đổi tình trạng làm việc", "/api/users/{id}/status", "PUT", "USER", Set.of(HR)));
        list.add(new Entry("Cấp lại mật khẩu tạm", "/api/users/{id}/reset-password", "PUT", "USER", Set.of(HR)));
        list.add(new Entry("Xem mục hồ sơ (ngân hàng, học vấn…)", "/api/users/{id}/*", "GET", "USER", Set.of(HR, MANAGER)));
        list.add(new Entry("Thêm mục hồ sơ", "/api/users/{id}/*", "POST", "USER", Set.of(HR)));
        list.add(new Entry("Sửa mục hồ sơ", "/api/users/{id}/*/{subId}", "PUT", "USER", Set.of(HR)));
        list.add(new Entry("Xóa mục hồ sơ", "/api/users/{id}/*/{subId}", "DELETE", "USER", Set.of(HR)));
        list.add(new Entry("Xem danh bạ", "/api/directory", "GET", "DIRECTORY", Set.of(HR, MANAGER, USER)));
        // Tổ chức
        crud(list, "DEPARTMENT", "/api/departments", "phòng ban", Set.of(HR, MANAGER, USER), Set.of(HR));
        crud(list, "POSITION", "/api/positions", "vị trí công việc", Set.of(HR, MANAGER, USER), Set.of(HR));
        crud(list, "COMPANY", "/api/companies", "công ty", Set.of(HR), Set.of());
        // Hợp đồng (GET /api/contracts/{id} cũng khớp /stats, /uncovered)
        crud(list, "CONTRACT", "/api/contracts", "hợp đồng", Set.of(HR), Set.of(HR));
        list.add(new Entry("Kích hoạt / chấm dứt hợp đồng", "/api/contracts/{id}/*", "PUT", "CONTRACT", Set.of(HR)));
        // Quyết định nhân sự (Trưởng phòng: phòng mình; GET /api/decisions/{id} cũng khớp /stats)
        list.add(new Entry("Xem danh sách quyết định nhân sự", "/api/decisions", "GET", "DECISION", Set.of(HR, MANAGER)));
        list.add(new Entry("Xem chi tiết quyết định nhân sự", "/api/decisions/{id}", "GET", "DECISION", Set.of(HR, MANAGER)));
        list.add(new Entry("Đề xuất quyết định nhân sự", "/api/decisions", "POST", "DECISION", Set.of(HR, MANAGER)));
        list.add(new Entry("Duyệt / từ chối quyết định nhân sự", "/api/decisions/{id}/*", "PUT", "DECISION", Set.of(HR)));
        // Lương (Phòng nhân sự)
        list.add(new Entry("Xem danh sách kỳ lương", "/api/payroll-periods", "GET", "PAYROLL", Set.of(HR)));
        list.add(new Entry("Xem chi tiết kỳ lương", "/api/payroll-periods/{id}", "GET", "PAYROLL", Set.of(HR)));
        list.add(new Entry("Tạo kỳ lương (tính phiếu lương)", "/api/payroll-periods", "POST", "PAYROLL", Set.of(HR)));
        list.add(new Entry("Xóa kỳ lương nháp", "/api/payroll-periods/{id}", "DELETE", "PAYROLL", Set.of(HR)));
        list.add(new Entry("Tính lại / chốt kỳ lương", "/api/payroll-periods/{id}/*", "PUT", "PAYROLL", Set.of(HR)));
        list.add(new Entry("Xem phiếu lương của kỳ", "/api/payroll-periods/{id}/payslips", "GET", "PAYROLL", Set.of(HR)));
        list.add(new Entry("Xuất bảng lương Excel", "/api/payroll-periods/{id}/export", "GET", "PAYROLL", Set.of(HR)));
        // Khen thưởng & vi phạm (GET /api/rewards/{id} cũng khớp /summary)
        crud(list, "REWARD", "/api/rewards", "khen thưởng / vi phạm", Set.of(HR), Set.of(HR));
        // Nội quy, chính sách, thông báo (bài đã công bố xem qua /api/me/announcements)
        crud(list, "ANNOUNCEMENT", "/api/announcements", "nội quy / thông báo", Set.of(HR), Set.of(HR));
        list.add(new Entry("Xem ai đã đọc nội quy / thông báo", "/api/announcements/{id}/reads", "GET", "ANNOUNCEMENT", Set.of(HR)));
        // Tài sản cấp phát (GET /api/assets/{id} cũng khớp /summary, /assignments)
        crud(list, "ASSET", "/api/assets", "tài sản", Set.of(HR), Set.of(HR));
        list.add(new Entry("Xem lịch sử cấp phát tài sản", "/api/assets/{id}/history", "GET", "ASSET", Set.of(HR)));
        list.add(new Entry("Cấp tài sản cho nhân viên", "/api/assets/{id}/assign", "POST", "ASSET", Set.of(HR)));
        list.add(new Entry("Thu hồi tài sản", "/api/assets/{id}/return", "PUT", "ASSET", Set.of(HR)));
        // Báo cáo (chỉ xem, xuất Excel)
        list.add(new Entry("Xem và xuất báo cáo", "/api/reports/**", "GET", "REPORT", Set.of(HR)));
        // Hệ thống
        crud(list, "ROLE", "/api/roles", "vai trò", Set.of(), Set.of());
        list.add(new Entry("Xem danh sách vai trò", "/api/roles", "GET", "ROLE", Set.of(HR)));
        crud(list, "PERMISSION", "/api/permissions", "quyền", Set.of(), Set.of());
        list.add(new Entry("Xem tổng quan", "/api/dashboard", "GET", "DASHBOARD", Set.of(HR)));
        // Nghỉ phép (Trưởng phòng: phạm vi phòng mình; GET /api/leaves/{id} cũng khớp /calendar)
        list.add(new Entry("Xem danh sách đơn nghỉ phép", "/api/leaves", "GET", "LEAVE", Set.of(HR, MANAGER)));
        list.add(new Entry("Xem chi tiết đơn nghỉ / lịch nghỉ", "/api/leaves/{id}", "GET", "LEAVE", Set.of(HR, MANAGER)));
        list.add(new Entry("Duyệt / từ chối đơn nghỉ phép", "/api/leaves/{id}/*", "PUT", "LEAVE", Set.of(HR, MANAGER)));
        list.add(new Entry("Xem quỹ phép năm", "/api/leave-balances", "GET", "LEAVE", Set.of(HR)));
        list.add(new Entry("Sửa số ngày phép được cấp", "/api/leave-balances/{id}", "PUT", "LEAVE", Set.of(HR)));
        // Chấm công (Trưởng phòng xem bảng công phòng mình)
        list.add(new Entry("Xem bảng công", "/api/attendances", "GET", "ATTENDANCE", Set.of(HR, MANAGER)));
        list.add(new Entry("Xuất bảng công Excel", "/api/attendances/export", "GET", "ATTENDANCE", Set.of(HR)));
        list.add(new Entry("Thêm công cho ngày chưa chấm", "/api/attendances", "POST", "ATTENDANCE", Set.of(HR)));
        list.add(new Entry("Sửa công", "/api/attendances/{id}", "PUT", "ATTENDANCE", Set.of(HR)));
        crud(list, "SHIFT", "/api/shifts", "ca làm việc", Set.of(HR), Set.of(HR));
        crud(list, "HOLIDAY", "/api/holidays", "ngày lễ", Set.of(HR), Set.of(HR));
        return dedupe(list);
    }

    /** Xem (danh sách + chi tiết) cấp cho viewRoles; thêm / sửa / xóa cấp cho editRoles. */
    private static void crud(List<Entry> list, String module, String path, String label, Set<String> viewRoles,
                             Set<String> editRoles) {
        list.add(new Entry("Xem danh sách " + label, path, "GET", module, viewRoles));
        list.add(new Entry("Xem chi tiết " + label, path + "/{id}", "GET", module, viewRoles));
        list.add(new Entry("Thêm " + label, path, "POST", module, editRoles));
        list.add(new Entry("Sửa " + label, path + "/{id}", "PUT", module, editRoles));
        list.add(new Entry("Xóa " + label, path + "/{id}", "DELETE", module, editRoles));
    }

    /** Cùng (đường dẫn, phương thức) khai báo nhiều lần thì lấy lần sau cùng. */
    private static List<Entry> dedupe(List<Entry> list) {
        java.util.Map<String, Entry> map = new java.util.LinkedHashMap<>();
        for (Entry e : list) map.put(e.method() + " " + e.apiPath(), e);
        return new ArrayList<>(map.values());
    }
}
