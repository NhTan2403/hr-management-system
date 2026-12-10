# Pages — Danh sách trang của frontend

Toàn bộ route khai báo ở `frontend/src/App.jsx`. Ứng dụng có **2 giao diện (layout)**:

- **Giao diện nhân viên** `/` — `components/UserLayout.jsx`: thanh menu ngang trên cùng, nội dung gọn ở giữa. Mọi tài khoản đã đăng nhập.
- **Giao diện quản trị** `/admin` — `components/AdminLayout.jsx`: menu dọc bên trái. Chỉ người có quyền quản lý (`useAuth().isAdmin`: SUPER_ADMIN, HR…); người khác vào sẽ thấy trang 403.

Đăng nhập xong: quản trị viên vào `/admin`, nhân viên vào `/`. Hai giao diện có nút chuyển qua lại.

| Đường dẫn | Trang | Ai vào được | API dùng |
|:---|:---|:---|:---|
| `/login` | `auth/AuthPages.jsx` → LoginPage | Chưa đăng nhập | `POST /api/auth/login` |
| `/contracts/:id/print` | `contract/ContractPrintPage.jsx`: bản in hợp đồng của chính mình | Đã đăng nhập | `GET /api/me/contracts`, `GET /api/me/profile` |
| `/doi-mat-khau` | `auth/FirstPasswordPage.jsx` (không có menu) | Tài khoản có `mustChangePassword` | `POST /api/auth/change-password` |
| **Giao diện nhân viên** | | | |
| `/` | `portal/UserHomePage.jsx`: lời chào, chấm công hôm nay, phép năm còn lại, bảng tin (bài ghim và bài mới, số bài chưa đọc), số đơn theo trạng thái, lối tắt | Đã đăng nhập | `GET /api/me/leaves/summary`, `GET /api/me/attendance`, `GET /api/me/leave-balance`, `GET /api/me/announcements` |
| `/announcements` | `announcement/MyAnnouncementsPage.jsx` ("Bảng tin"): tab Tất cả / Nội quy / Chính sách / Thông báo, đánh dấu chưa đọc | Đã đăng nhập | `GET /api/me/announcements` |
| `/announcements/:id` | `announcement/AnnouncementDetailPage.jsx`: đọc bài; thông báo mở là tính đã đọc, nội quy / chính sách có nút "Tôi đã đọc và hiểu" | Đã đăng nhập | `/api/me/announcements/{id}`, `POST …/read` |
| `/attendance` | `attendance/MyAttendancePage.jsx`: đồng hồ, nút Vào ca / Ra ca, thẻ tổng hợp tháng, lịch tháng (giờ vào – ra, công, phép, lễ, vắng) | Đã đăng nhập | `/api/me/attendance`, `/check-in`, `/check-out` |
| `/leaves` | `leave/MyLeavesPage.jsx`: thẻ quỹ phép (được cấp, đã nghỉ, đang chờ, còn có thể xin), tab Đơn của tôi / Lịch nghỉ của phòng; form gửi đơn xem trước số ngày làm việc, ngày lễ, cảnh báo vượt quỹ | Đã đăng nhập | `/api/me/leaves`, `/preview`, `/team`, `GET /api/me/leave-balance` |
| `/payslips` | `payroll/MyPayslipsPage.jsx`: chọn tháng (kỳ đã chốt), phiếu lương chi tiết từng dòng | Đã đăng nhập | `GET /api/me/payslips` |
| `/directory` | `portal/DirectoryPage.jsx`: thẻ nhân viên, tìm kiếm, lọc theo phòng | Quyền `GET /api/directory` | `GET /api/directory`, `GET /api/departments` |
| `/org` | `org/OrgChartPage.jsx`: sơ đồ tổ chức dạng cây | Quyền `GET /api/departments` | `GET /api/departments/tree` |
| `/profile` | `auth/ProfilePage.jsx` ("Của tôi"): các tab Công việc, Cá nhân, Ngân hàng, Học vấn – kinh nghiệm, Gia đình – liên hệ, Hợp đồng, Quá trình công tác (tự đề xuất, rút đề xuất, biểu đồ lương), Khen thưởng, Tài sản, Đổi mật khẩu | Đã đăng nhập | `GET /api/me/profile`, `PUT /api/auth/me`, `/api/me/{kind}`, `GET /api/me/contracts`, `POST /api/auth/change-password`, `POST /api/files` |
| **Giao diện quản trị** | | | |
| `/admin` | `dashboard/DashboardPage.jsx` | Quản trị (số liệu cần quyền `GET /api/dashboard`) | `GET /api/dashboard` |
| `/admin/employees` | `employee/EmployeeListPage.jsx`: danh sách theo tab cột (Tổng quan, Lương và phúc lợi, Thuế – bảo hiểm…), lọc tình trạng / phòng ban / loại nhân sự (giữ trên URL) | Quyền `GET /api/users` (trưởng phòng thấy phòng mình, không thấy lương) | `GET /api/users`, `POST /api/users` |
| `/admin/employees/:id` | `employee/EmployeeProfilePage.jsx`: hồ sơ theo tab (có tab Hợp đồng, Khen thưởng, Tài sản, Quá trình công tác — dòng thời gian quyết định và biểu đồ lương — khi có quyền), sửa, đổi tình trạng, cấp lại mật khẩu tạm, xóa | Quyền `GET /api/users` (nút theo quyền) | `/api/users/{id}`, `/api/users/{id}/{kind}`, `/status`, `/reset-password` |
| `/admin/contracts` | `contract/ContractListPage.jsx`: thẻ số liệu (đang hiệu lực, thử việc, sắp hết hạn, hết hạn, nháp, chưa có hợp đồng), tab lọc nhanh, tìm kiếm, lọc loại / phòng ban (giữ trên URL); hộp thoại chi tiết với Sửa / Kích hoạt / Chấm dứt / Xóa nháp / In | Quyền `GET /api/contracts` | `/api/contracts`, `/stats`, `/uncovered`, `/api/users/{id}` |
| `/admin/contracts/:id/print` | `contract/ContractPrintPage.jsx` (không có menu): bản in A4, nút In / lưu PDF | Quyền `GET /api/contracts` | `GET /api/contracts/{id}`, `GET /api/users/{id}`, `GET /api/companies/{id}` |
| `/admin/decisions` | `decision/DecisionListPage.jsx`: thẻ số liệu theo trạng thái (bấm để lọc), lọc loại / phòng ban, tìm kiếm (giữ trên URL); đề xuất (form theo loại, hiện phòng / vị trí / lương hiện tại và khung lương), duyệt / từ chối | Quyền `GET /api/decisions` (Trưởng phòng: phòng mình, không thấy lương cũ; duyệt cần `PUT /api/decisions/{id}/*`) | `/api/decisions`, `/stats`, `/api/users`, `/api/departments`, `/api/positions` |
| `/admin/payroll` | `payroll/PayrollListPage.jsx`: kỳ lương theo năm kèm tổng, tạo kỳ (tính ngay) | Quyền `GET /api/payroll-periods` | `/api/payroll-periods` |
| `/admin/payroll/:id` | `payroll/PayrollDetailPage.jsx`: thẻ tổng, thông số đã dùng, phiếu lương (lọc phòng ban, tìm kiếm), phiếu chi tiết, tính lại / chốt / xóa nháp, xuất Excel | Quyền `GET /api/payroll-periods` | `/api/payroll-periods/{id}`, `/payslips`, `/export`, `/recalculate`, `/lock` |
| `/admin/assets` | `asset/AssetPage.jsx` (CrudPage): thẻ tổng, lọc tình trạng / loại, tìm theo người giữ; nút Cấp, Thu hồi (ghi tình trạng), Lịch sử từng tài sản | Quyền `GET /api/assets` | `/api/assets`, `/summary`, `/{id}/assign`, `/{id}/return`, `/{id}/history`, `/api/users` |
| `/admin/announcements` | `announcement/AnnouncementPage.jsx` (CrudPage): lọc loại / trạng thái, soạn có xem trước, đăng ngay / hẹn giờ / nháp / gỡ, ghim; cột Đã đọc (x/y) mở danh sách ai đã đọc / chưa đọc | Quyền `GET /api/announcements` | `/api/announcements`, `/{id}/reads` |
| `/admin/reports` | `report/ReportsPage.jsx`: 5 tab (Chi phí lương, Cơ cấu nhân sự, Biến động, Hợp đồng sắp hết hạn, Đi trễ); thẻ số liệu, biểu đồ cột (rê chuột xem số), thanh ngang theo nhóm, bảng; nút Xuất Excel theo tab đang xem. Biểu đồ tự vẽ bằng SVG (`report/Charts.jsx`), không thêm thư viện | Quyền `GET /api/reports/**` | `/api/reports/*`, `/api/reports/{name}/export` |
| `/admin/rewards` | `reward/RewardPage.jsx` (CrudPage): thẻ tổng, lọc loại / tháng lương, tìm kiếm; khoản thuộc kỳ đã chốt không sửa / xóa | Quyền `GET /api/rewards` | `/api/rewards`, `/summary`, `/api/users` |
| `/admin/attendance` | `attendance/TimesheetPage.jsx`: bảng công tháng (người × ngày, ký hiệu 1 / 0,5 / ! / V / P / Ô / KL / L, chấm trễ – sớm, cột tổng), lọc tháng / phòng ban / tìm kiếm (giữ trên URL); bấm ô để thêm / sửa công kèm lý do; Xuất Excel | Quyền `GET /api/attendances` (Trưởng phòng: phòng mình, chỉ xem; sửa cần `PUT /api/attendances/{id}`, xuất cần `GET /api/attendances/export`) | `/api/attendances`, `/export`, `/api/departments` |
| `/admin/leaves` | `leave/LeaveReviewPage.jsx`: tab Đơn nghỉ (lọc trạng thái, loại, phòng ban, tìm kiếm; duyệt / từ chối có lý do) và Lịch nghỉ tháng | Quyền `GET /api/leaves` (Trưởng phòng: phòng mình; duyệt cần `PUT /api/leaves/{id}/*`) | `/api/leaves`, `/calendar`, `/api/me/leaves/preview` (ngày lễ trên lịch) |
| `/admin/leave-balances` | `leave/LeaveBalancePage.jsx`: quỹ phép năm từng người theo năm, lọc phòng ban, sửa số ngày được cấp | Quyền `GET /api/leave-balances` | `/api/leave-balances` |
| `/admin/shifts` | `attendance/ShiftPage.jsx` (CrudPage) | Quyền `GET /api/shifts` | `/api/shifts` |
| `/admin/holidays` | `attendance/HolidayPage.jsx` (CrudPage, chọn năm) | Quyền `GET /api/holidays` | `/api/holidays` |
| `/admin/org` | `org/OrgChartPage.jsx` | Quyền `GET /api/departments` | `GET /api/departments/tree` |
| `/admin/departments` | `department/DepartmentPage.jsx` | Quyền `GET /api/departments`; menu chỉ hiện với người sửa được | `/api/departments`, `/api/users?departmentId=`, `/api/companies` |
| `/admin/positions` | `position/PositionPage.jsx` | Quyền `GET /api/positions`; menu chỉ hiện với người sửa được | `/api/positions`, `/api/departments` |
| `/admin/companies` | `company/CompanyPage.jsx` | Quyền `GET /api/companies` | `/api/companies`, `POST /api/files` |
| `/admin/roles` | `role/RolePage.jsx` | Quyền `GET /api/roles` | `/api/roles`, `/api/permissions` |
| `/admin/permissions` | `permission/PermissionPage.jsx` | Quyền `GET /api/permissions` | `/api/permissions` |
| `/admin/profile` | `auth/ProfilePage.jsx` | Quản trị | như `/profile` |
| còn lại | NotFoundPage (404), trong layout tương ứng | Đã đăng nhập | — |

Menu quản trị: Tổng quan, Báo cáo, rồi các nhóm **Nhân sự** (Hồ sơ nhân sự, Hợp đồng, Quyết định nhân sự, Kỳ lương, Khen thưởng & vi phạm, Tài sản cấp phát, Nội quy & thông báo), **Chấm công & nghỉ phép** (Bảng công, Duyệt nghỉ phép, Quỹ phép năm, Ca làm việc, Ngày lễ), **Tổ chức** (Sơ đồ tổ chức, Phòng ban, Vị trí công việc, Công ty), **Hệ thống** (Vai trò, Quyền). Trang tài khoản `/admin/users` cũ được thay bằng `/admin/employees` (mỗi nhân viên là một tài khoản).

### Form nhân sự

`employee/EmployeeForm.jsx` dùng cho thêm và sửa:

- Chọn phòng ban thì công ty tự lấy theo phòng (ô công ty khóa lại); danh sách vị trí chỉ còn vị trí dùng chung và vị trí của phòng đó hoặc phòng cha.
- Khung lương của vị trí hiện dưới ô lương. Lỗi từng ô (ví dụ lương ngoài khung) hiện ngay dưới ô.
- Phòng nhân sự chỉ thấy vai trò `USER`, `MANAGER` để gán.
- Ô "Ca làm việc": để trống thì nhân viên chấm công theo ca đầu tiên trong danh mục ca.
- Nhân viên đã có hợp đồng áp dụng (`contractManaged`): ô chức danh, lương, phụ cấp bị khóa, ghi chú "Lấy theo hợp đồng lao động".

### Form hợp đồng

`contract/ContractParts.jsx` (`ContractFormModal`, `ContractDetailModal`) dùng chung cho trang hợp đồng và tab Hợp đồng trong hồ sơ: chọn nhân viên thì tự điền chức danh, lương, phụ cấp hiện tại; danh sách chức danh lọc theo phòng; đổi loại hợp đồng thì gợi ý ngày hết hạn (nút 1 / 2 tháng cho thử việc, 12 / 24 / 36 tháng cho có thời hạn).

Form phòng ban: ô trưởng phòng chỉ liệt kê nhân viên thuộc phòng; khi thêm phòng mới ô này bị khóa (chưa có thành viên).

## Hành vi chung

- **Chưa đăng nhập** mà vào trang bên trong → chuyển về `/login`; đăng nhập xong quay lại đúng trang định vào.
- **Đã đăng nhập** mà vào `/login` → chuyển vào trong (`/admin` hoặc `/`).
- **Còn mật khẩu tạm** (quản trị viên vừa tạo tài khoản): vào trang nào cũng bị chuyển tới `/doi-mat-khau`; đổi xong mới vào được giao diện của mình.
- **Không có quyền xem** → trang 403; mục menu tương ứng cũng bị ẩn. Nút Thêm / Sửa / Xóa chỉ hiện khi có quyền `POST` / `PUT` / `DELETE` tương ứng.
- **Phiên hết hạn**: access token hết hạn được đổi ngầm bằng refresh token; chỉ khi refresh token cũng hết hạn mới bị đưa về `/login`.
- Mỗi trang danh sách có đủ 3 trạng thái: đang tải, lỗi (kèm nút Thử lại), không có dữ liệu.
- Thêm và sửa mở trong hộp thoại ngay trên trang danh sách (không có route `/create`, `/:id/edit` riêng); xóa luôn hỏi xác nhận.

## Cấu trúc thư mục frontend

```
frontend/src/
├── config/        api.js (Axios, token, tự đổi token), format.js (nhãn tiếng Việt, tiền, thâm niên, tuổi, ngày / tháng)
├── components/    Dùng chung: AdminLayout, UserLayout, Button, Fields, DataTable, CrudPage, Modal, States, Toast, Avatar, ImageUpload, MonthPicker, useOptions…
├── auth/          AuthContext, Guards, AuthPages (đăng nhập), FirstPasswordPage, ProfilePage ("Của tôi")
├── portal/        Giao diện nhân viên: UserHomePage, DirectoryPage
├── employee/      EmployeeListPage, EmployeeProfilePage, EmployeeForm
├── profile/       profileKinds.js (khai báo 5 loại mục hồ sơ), ProfileItemsSection, ProfileView
├── department/    DepartmentPage
├── position/      PositionPage
├── org/           OrgChartPage
├── contract/      ContractListPage, ContractParts (form, chi tiết, nhãn), EmployeeContracts (tab hồ sơ), ContractPrintPage
├── decision/      DecisionListPage, DecisionParts (form đề xuất, duyệt, biểu đồ lương SVG), EmployeeDecisions (tab hồ sơ)
├── payroll/       PayrollListPage, PayrollDetailPage (quản trị), MyPayslipsPage (nhân viên), PayslipParts (nhãn trạng thái, phiếu chi tiết)
├── reward/        RewardPage (quản trị), EmployeeRewards (tab hồ sơ, "Của tôi")
├── attendance/    MyAttendancePage (nhân viên), TimesheetPage (bảng công), ShiftPage, HolidayPage, attendanceParts (trạng thái ngày, chú thích, thẻ tổng)
├── leave/         MyLeavesPage (nhân viên), LeaveReviewPage, LeaveBalancePage (quản trị), LeaveParts (thẻ quỹ phép, lịch nghỉ), LeaveStatus
├── dashboard/     DashboardPage
├── company/       CompanyPage
├── role/          RolePage
└── permission/    PermissionPage
```

Trang quản lý mới: sao chép `department/DepartmentPage.jsx` hoặc `position/PositionPage.jsx` — chỉ cần khai báo cột, các ô nhập và cách đổi dữ liệu; phần tìm kiếm, phân trang, hộp thoại, xóa do `components/CrudPage.jsx` lo. Trang chỉ xem: thêm `readOnly`. Thêm một loại mục hồ sơ mới: khai báo trong `profile/profileKinds.js`.
