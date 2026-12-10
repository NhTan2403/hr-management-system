# Hướng dẫn đọc code

Tài liệu cho người mới mở dự án: thư mục nào là code, mỗi chức năng nằm ở đâu, một request đi qua những file nào.

## 1. Code thật và thư mục tự sinh

Mở dự án bằng trình soạn thảo sẽ thấy rất nhiều file. Phần lớn do công cụ build tự sinh ra, không phải code của dự án.

| Thư mục | Là gì |
|:---|:---|
| `backend/target/` | Maven tạo khi build / chạy test: file `.class` đã biên dịch, `inputFiles.lst`, `surefire-reports/` (kết quả test) |
| `frontend/node_modules/` | Thư viện JavaScript tải về bằng `npm install` |
| `frontend/dist/` | Bản giao diện đã đóng gói bằng `npm run build` |
| `backend/uploads/` | Ảnh tải lên khi chạy thử trên máy |

Các thư mục trên đã khai báo trong `.gitignore`, không có trên GitHub. Xóa đi thì chạy lại lệnh build là có lại.

Code của dự án là các file được git theo dõi (khoảng 140 file, xem bằng `git ls-files`): `backend/src` (Java), `frontend/src` (React), tài liệu `docs/`, cấu hình CI/CD `.github/workflows/`, `README.md`.

## 2. Cây thư mục rút gọn

**Backend** — [`backend/src/main/java/vn/stu/mvp/`](../backend/src/main/java/vn/stu/mvp)

```
vn/stu/mvp/
├── BackendApplication.java  điểm khởi động backend
├── auth/        đăng nhập, refresh token, hồ sơ của tôi, đổi mật khẩu
├── security/    kiểm tra token, phân quyền cho mọi request, phạm vi dữ liệu của trưởng phòng (DataScope)
├── leave/       nghỉ phép: nhận đơn, kiểm tra quy tắc, lưu, duyệt / từ chối; quỹ phép năm
├── attendance/  chấm công: ca làm việc, ngày lễ, vào / ra ca, bảng công, xuất Excel
├── user/        hồ sơ nhân sự kèm tài khoản: thêm, sửa, tình trạng làm việc, cấp lại mật khẩu
├── contract/    hợp đồng lao động: quy tắc, kích hoạt, chấm dứt, job hằng ngày
├── decision/    quyết định nhân sự: đề xuất, duyệt, áp dụng vào hồ sơ, lịch sử lương
├── payroll/     lương: kỳ lương, tính phiếu (bảo hiểm, thuế), chốt, xuất Excel
├── reward/      khen thưởng & vi phạm, nối vào kỳ lương
├── report/      báo cáo chỉ đọc, xuất Excel
├── announcement/ nội quy, chính sách, thông báo, xác nhận đã đọc
├── asset/       tài sản cấp phát: danh mục, cấp, thu hồi
├── profile/     mục hồ sơ: ngân hàng, học vấn, kinh nghiệm, người phụ thuộc, liên hệ khẩn cấp
├── department/  phòng ban dạng cây, trưởng phòng, sơ đồ tổ chức
├── position/    vị trí công việc, khung lương
├── directory/   danh bạ (không có lương, giấy tờ)
├── company/     công ty thành viên
├── role/        vai trò (USER, MANAGER, HR, SUPER_ADMIN và vai trò tự tạo)
├── permission/  quyền: mỗi quyền là một phương thức + một đường dẫn API
├── dashboard/   số liệu trang tổng quan
├── file/        tải ảnh đại diện, logo lên máy chủ
├── seed/        tạo sẵn quyền, vai trò, tài khoản quản trị; dữ liệu mẫu
└── common/      dùng chung: báo lỗi, phân trang, sắp xếp, số phiên bản
```

Ngoài code Java:

- [`backend/src/main/resources/application.yml`](../backend/src/main/resources/application.yml) — cấu hình: kết nối cơ sở dữ liệu, thời hạn token, thư mục ảnh.
- [`backend/src/main/resources/db/migration/`](../backend/src/main/resources/db/migration) — file SQL tạo và sửa bảng, Flyway tự chạy khi backend khởi động.
- [`backend/src/test/`](../backend/src/test) — test tự động, mỗi chức năng một file.
- [`backend/pom.xml`](../backend/pom.xml) — danh sách thư viện của backend (Maven đọc file này).

**Frontend** — [`frontend/src/`](../frontend/src)

```
src/
├── main.jsx, App.jsx  điểm khởi động; App.jsx khai báo mọi đường dẫn trang
├── config/      api.js: gọi backend, tự gắn token, tự đổi token khi hết hạn
├── components/  khối giao diện dùng chung: nút, bảng, hộp thoại, layout nhân viên / quản trị
├── auth/        đăng nhập, đổi mật khẩu lần đầu, trang "Của tôi", chặn trang theo quyền
├── portal/      giao diện nhân viên: trang chủ, danh bạ
├── employee/    danh sách, hồ sơ chi tiết, form thêm / sửa nhân sự
├── profile/     các mục hồ sơ dùng chung cho trang quản trị và trang "Của tôi"
├── org/         sơ đồ tổ chức
├── contract/    trang hợp đồng, form, tab hợp đồng trong hồ sơ, bản in
├── decision/    trang quyết định nhân sự, form đề xuất, tab quá trình công tác, biểu đồ lương
├── payroll/     kỳ lương, chi tiết kỳ, phiếu lương của tôi
├── reward/      khen thưởng & vi phạm, tab trong hồ sơ
├── report/      trang Báo cáo, biểu đồ SVG
├── announcement/ quản lý bài đăng, bảng tin nhân viên
├── asset/       trang Tài sản cấp phát, tab tài sản trong hồ sơ
├── leave/       nghỉ phép: "Nghỉ phép của tôi", trang duyệt đơn, quỹ phép năm
├── attendance/  chấm công của tôi, bảng công, ca làm việc, ngày lễ
├── dashboard/   trang tổng quan của quản trị
├── department/, position/, company/, role/, permission/   các trang quản lý
└── index.css    màu sắc, kiểu chữ chung
```

## 3. Một chức năng backend gồm những file nào

Mỗi thư mục chức năng ở backend có 4–5 file, mỗi file một việc. Ví dụ [`leave/`](../backend/src/main/java/vn/stu/mvp/leave):

| File | Loại | Làm gì |
|:---|:---|:---|
| `LeaveRequest.java` | **Entity** — lớp Java ứng với một bảng | Mô tả bảng `leave_requests` có những cột nào |
| `LeaveRequestRepository.java` | **Repository** — lớp đọc / ghi cơ sở dữ liệu | Lưu, tìm, đếm đơn; câu truy vấn kiểm tra trùng ngày |
| `LeaveService.java` | **Service** — nơi đặt quy tắc nghiệp vụ | Kiểm tra quy tắc rồi mới cho lưu |
| `LeaveController.java` | **Controller** — nơi nhận request từ frontend | Khai báo đường dẫn API, ví dụ `POST /api/me/leaves` |
| `LeaveDtos.java` | **DTO** — dạng dữ liệu nhận vào / trả ra | Đơn gửi lên gồm gì, trả về gồm gì |

**Luồng "nhân viên bấm Gửi đơn":**

1. **Giao diện** — [`frontend/src/leave/MyLeavesPage.jsx`](../frontend/src/leave/MyLeavesPage.jsx): bấm "Gửi đơn" thì gọi `http.post('/api/me/leaves', …)` với loại nghỉ, ngày bắt đầu, ngày kết thúc, lý do.
2. **Gửi đi** — [`frontend/src/config/api.js`](../frontend/src/config/api.js) gắn token đăng nhập vào request.
3. **Kiểm tra đăng nhập** — [`security/SecurityConfig.java`](../backend/src/main/java/vn/stu/mvp/security/SecurityConfig.java): `/api/me/**` chỉ cần đã đăng nhập.
4. **Controller** — `LeaveController.create`: kiểm tra ô bắt buộc (khai báo trong `LeaveDtos.java`), lấy id người đang đăng nhập từ token, chuyển cho Service.
5. **Service** — `LeaveService.create` kiểm tra lần lượt: ngày kết thúc không trước ngày bắt đầu; không xin nghỉ ngày đã qua; tối đa 30 ngày; không trùng ngày với đơn đang chờ hoặc đã duyệt. Sai quy tắc nào thì trả thông báo lỗi tiếng Việt cho giao diện.
6. **Repository** — `LeaveRequestRepository` lưu đơn vào bảng `leave_requests` với trạng thái `PENDING` (chờ duyệt).
7. Kết quả trả về giao diện, danh sách đơn tự cập nhật.

Các chức năng khác (`department/`, `position/`, `company/`, …) đi cùng một đường như vậy.

## 4. Tìm nhanh: muốn xem phần nào thì mở file nào

| Phần | File |
|:---|:---|
| Đăng nhập, refresh token, đổi mật khẩu | [`auth/AuthService.java`](../backend/src/main/java/vn/stu/mvp/auth/AuthService.java) · giao diện [`frontend/src/auth/`](../frontend/src/auth) |
| Tạo token (JWT), thời hạn token | [`security/JwtService.java`](../backend/src/main/java/vn/stu/mvp/security/JwtService.java) · `application.yml` (`access-token-minutes`, `refresh-token-days`) |
| Phân quyền theo vai trò | [`security/PermissionAuthorizationManager.java`](../backend/src/main/java/vn/stu/mvp/security/PermissionAuthorizationManager.java) · API nào công khai: [`security/SecurityConfig.java`](../backend/src/main/java/vn/stu/mvp/security/SecurityConfig.java) |
| Quyền mặc định của từng vai trò | [`seed/PermissionCatalog.java`](../backend/src/main/java/vn/stu/mvp/seed/PermissionCatalog.java) · tạo khi khởi động: [`seed/DatabaseSeeder.java`](../backend/src/main/java/vn/stu/mvp/seed/DatabaseSeeder.java) · dữ liệu mẫu: [`seed/SampleDataSeeder.java`](../backend/src/main/java/vn/stu/mvp/seed/SampleDataSeeder.java) |
| Tạo tài khoản, đổi mật khẩu lần đầu | [`user/UserService.java`](../backend/src/main/java/vn/stu/mvp/user/UserService.java) · [`frontend/src/auth/FirstPasswordPage.jsx`](../frontend/src/auth/FirstPasswordPage.jsx) |
| Gửi và duyệt đơn nghỉ | [`leave/LeaveService.java`](../backend/src/main/java/vn/stu/mvp/leave/LeaveService.java) (`create`, `review`) · [`MyLeavesPage.jsx`](../frontend/src/leave/MyLeavesPage.jsx), [`LeaveReviewPage.jsx`](../frontend/src/leave/LeaveReviewPage.jsx) |
| Hồ sơ nhân sự, tình trạng làm việc | [`user/UserService.java`](../backend/src/main/java/vn/stu/mvp/user/UserService.java) (`apply` chứa các quy tắc toàn vẹn) · [`frontend/src/employee/`](../frontend/src/employee) |
| Trưởng phòng chỉ thấy phòng mình | [`security/DataScope.java`](../backend/src/main/java/vn/stu/mvp/security/DataScope.java) |
| Mục hồ sơ (ngân hàng, học vấn…) | [`profile/ProfileItemService.java`](../backend/src/main/java/vn/stu/mvp/profile/ProfileItemService.java) · [`frontend/src/profile/profileKinds.js`](../frontend/src/profile/profileKinds.js) |
| Quỹ phép, số ngày làm việc của đơn | [`leave/LeavePolicy.java`](../backend/src/main/java/vn/stu/mvp/leave/LeavePolicy.java), [`leave/LeaveBalanceService.java`](../backend/src/main/java/vn/stu/mvp/leave/LeaveBalanceService.java), [`attendance/WorkCalendar.java`](../backend/src/main/java/vn/stu/mvp/attendance/WorkCalendar.java) · [`LeaveBalancePage.jsx`](../frontend/src/leave/LeaveBalancePage.jsx) |
| Chấm công, tính trễ / sớm / công, bảng công | [`attendance/AttendanceService.java`](../backend/src/main/java/vn/stu/mvp/attendance/AttendanceService.java), [`attendance/AttendanceCalc.java`](../backend/src/main/java/vn/stu/mvp/attendance/AttendanceCalc.java) · [`MyAttendancePage.jsx`](../frontend/src/attendance/MyAttendancePage.jsx), [`TimesheetPage.jsx`](../frontend/src/attendance/TimesheetPage.jsx) |
| Tính lương, bảo hiểm, thuế TNCN | [`payroll/PayrollCalculator.java`](../backend/src/main/java/vn/stu/mvp/payroll/PayrollCalculator.java), [`payroll/TaxTable.java`](../backend/src/main/java/vn/stu/mvp/payroll/TaxTable.java), [`payroll/PayrollService.java`](../backend/src/main/java/vn/stu/mvp/payroll/PayrollService.java) · [`frontend/src/payroll/`](../frontend/src/payroll) |
| Quyết định nhân sự, áp dụng vào hồ sơ | [`decision/DecisionService.java`](../backend/src/main/java/vn/stu/mvp/decision/DecisionService.java) · [`frontend/src/decision/`](../frontend/src/decision) |
| Hợp đồng, job hết hạn | [`contract/ContractService.java`](../backend/src/main/java/vn/stu/mvp/contract/ContractService.java), [`contract/ContractJob.java`](../backend/src/main/java/vn/stu/mvp/contract/ContractJob.java) · [`frontend/src/contract/`](../frontend/src/contract) |
| Phòng ban, vị trí, sơ đồ tổ chức | [`department/DepartmentService.java`](../backend/src/main/java/vn/stu/mvp/department/DepartmentService.java), [`position/PositionService.java`](../backend/src/main/java/vn/stu/mvp/position/PositionService.java) · [`OrgChartPage.jsx`](../frontend/src/org/OrgChartPage.jsx) |
| Tải ảnh lên | [`file/FileStorageService.java`](../backend/src/main/java/vn/stu/mvp/file/FileStorageService.java) · [`frontend/src/components/ImageUpload.jsx`](../frontend/src/components/ImageUpload.jsx) |
| Bảng trong cơ sở dữ liệu | [`DATABASE.md`](DATABASE.md) (có hình ERD) · [`db/migration/`](../backend/src/main/resources/db/migration) |
| Kết nối cơ sở dữ liệu | [`application.yml`](../backend/src/main/resources/application.yml) (`DB_URL`, `DB_USER`, `DB_PASSWORD` lấy từ biến môi trường) |
| CI/CD | [`.github/workflows/deploy.yml`](../.github/workflows/deploy.yml) · [`backend/Dockerfile`](../backend/Dockerfile) |
| Danh sách API | [`API_CONTRACT.md`](API_CONTRACT.md) · Swagger UI ở `/swagger-ui.html` của backend |
| Hai giao diện nhân viên / quản trị | [`frontend/src/App.jsx`](../frontend/src/App.jsx) · [`UserLayout.jsx`](../frontend/src/components/UserLayout.jsx), [`AdminLayout.jsx`](../frontend/src/components/AdminLayout.jsx) |

## 5. Chạy thử trên máy

Cần Java 17, Node và Docker. Thứ tự: bật MySQL bằng `docker compose up -d` → chạy backend → chạy frontend. Lệnh đầy đủ, tài khoản quản trị đầu tiên và dữ liệu mẫu xem ở [README — Chạy trên máy](../README.md#chạy-trên-máy).

## 6. Lưu ý khi mở bằng VS Code

- `backend/target/`, `frontend/node_modules/`, `frontend/dist/` là thư mục build tự sinh; báo lỗi hay gạch đỏ trong đó thì bỏ qua.
- Extension *Oracle Java (Java Platform Support)* cần Java 21 và báo lỗi "Cannot run on older versions of Java than Java 21". Dự án dùng Java 17: tắt extension đó, dùng *Language Support for Java by Red Hat*.
- Khi `backend/pom.xml` thay đổi, VS Code hỏi có đồng bộ lại cấu hình build không ("Build file was modified"): chọn **Yes** để nạp lại danh sách thư viện.
