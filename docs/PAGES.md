# Pages — Danh sách trang của frontend

Toàn bộ route khai báo ở `frontend/src/App.jsx`. Ứng dụng có **2 giao diện (layout)**:

- **Giao diện nhân viên** `/` — `components/UserLayout.jsx`: thanh menu ngang trên cùng, nội dung gọn ở giữa. Mọi tài khoản đã đăng nhập.
- **Giao diện quản trị** `/admin` — `components/AdminLayout.jsx`: menu dọc bên trái. Chỉ người có quyền quản lý (`useAuth().isAdmin`: SUPER_ADMIN, HR…); người khác vào sẽ thấy trang 403.

Đăng nhập xong: quản trị viên vào `/admin`, nhân viên vào `/`. Hai giao diện có nút chuyển qua lại.

| Đường dẫn | Trang | Ai vào được | API dùng |
|:---|:---|:---|:---|
| `/login` | `auth/AuthPages.jsx` → LoginPage | Chưa đăng nhập | `POST /api/auth/login` |
| `/doi-mat-khau` | `auth/FirstPasswordPage.jsx` (không có menu) | Tài khoản có `mustChangePassword` | `POST /api/auth/change-password` |
| **Giao diện nhân viên** | | | |
| `/` | `portal/UserHomePage.jsx` | Đã đăng nhập | `GET /api/me/leaves/summary` |
| `/leaves` | `leave/MyLeavesPage.jsx` | Đã đăng nhập | `/api/me/leaves` |
| `/directory` | `portal/DirectoryPage.jsx`: thẻ nhân viên, tìm kiếm, lọc theo phòng | Quyền `GET /api/directory` | `GET /api/directory`, `GET /api/departments` |
| `/org` | `org/OrgChartPage.jsx`: sơ đồ tổ chức dạng cây | Quyền `GET /api/departments` | `GET /api/departments/tree` |
| `/profile` | `auth/ProfilePage.jsx` ("Của tôi"): các tab Công việc, Cá nhân, Ngân hàng, Học vấn – kinh nghiệm, Gia đình – liên hệ, Đổi mật khẩu | Đã đăng nhập | `GET /api/me/profile`, `PUT /api/auth/me`, `/api/me/{kind}`, `POST /api/auth/change-password`, `POST /api/files` |
| **Giao diện quản trị** | | | |
| `/admin` | `dashboard/DashboardPage.jsx` | Quản trị (số liệu cần quyền `GET /api/dashboard`) | `GET /api/dashboard` |
| `/admin/employees` | `employee/EmployeeListPage.jsx`: danh sách theo tab cột (Tổng quan, Lương và phúc lợi, Thuế – bảo hiểm…), lọc tình trạng / phòng ban / loại nhân sự (giữ trên URL) | Quyền `GET /api/users` (trưởng phòng thấy phòng mình, không thấy lương) | `GET /api/users`, `POST /api/users` |
| `/admin/employees/:id` | `employee/EmployeeProfilePage.jsx`: hồ sơ theo tab, sửa, đổi tình trạng, cấp lại mật khẩu tạm, xóa | Quyền `GET /api/users` (nút theo quyền) | `/api/users/{id}`, `/api/users/{id}/{kind}`, `/status`, `/reset-password` |
| `/admin/leaves` | `leave/LeaveReviewPage.jsx` | Quyền `GET /api/leaves` (duyệt cần `PUT /api/leaves/{id}/*`) | `/api/leaves` |
| `/admin/org` | `org/OrgChartPage.jsx` | Quyền `GET /api/departments` | `GET /api/departments/tree` |
| `/admin/departments` | `department/DepartmentPage.jsx` | Quyền `GET /api/departments`; menu chỉ hiện với người sửa được | `/api/departments`, `/api/users?departmentId=`, `/api/companies` |
| `/admin/positions` | `position/PositionPage.jsx` | Quyền `GET /api/positions`; menu chỉ hiện với người sửa được | `/api/positions`, `/api/departments` |
| `/admin/companies` | `company/CompanyPage.jsx` | Quyền `GET /api/companies` | `/api/companies`, `POST /api/files` |
| `/admin/roles` | `role/RolePage.jsx` | Quyền `GET /api/roles` | `/api/roles`, `/api/permissions` |
| `/admin/permissions` | `permission/PermissionPage.jsx` | Quyền `GET /api/permissions` | `/api/permissions` |
| `/admin/profile` | `auth/ProfilePage.jsx` | Quản trị | như `/profile` |
| còn lại | NotFoundPage (404), trong layout tương ứng | Đã đăng nhập | — |

Menu quản trị chia nhóm: **Nhân sự** (Hồ sơ nhân sự, Duyệt nghỉ phép), **Tổ chức** (Sơ đồ tổ chức, Phòng ban, Vị trí công việc, Công ty), **Hệ thống** (Vai trò, Quyền). Trang tài khoản `/admin/users` cũ được thay bằng `/admin/employees` (mỗi nhân viên là một tài khoản).

### Form nhân sự

`employee/EmployeeForm.jsx` dùng cho thêm và sửa:

- Chọn phòng ban thì công ty tự lấy theo phòng (ô công ty khóa lại); danh sách vị trí chỉ còn vị trí dùng chung và vị trí của phòng đó hoặc phòng cha.
- Khung lương của vị trí hiện dưới ô lương. Lỗi từng ô (ví dụ lương ngoài khung) hiện ngay dưới ô.
- Phòng nhân sự chỉ thấy vai trò `USER`, `MANAGER` để gán.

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
├── config/        api.js (Axios, token, tự đổi token), format.js (nhãn tiếng Việt, tiền, thâm niên, tuổi)
├── components/    Dùng chung: AdminLayout, UserLayout, Button, Fields, DataTable, CrudPage, Modal, States, Toast, Avatar, ImageUpload, useOptions…
├── auth/          AuthContext, Guards, AuthPages (đăng nhập), FirstPasswordPage, ProfilePage ("Của tôi")
├── portal/        Giao diện nhân viên: UserHomePage, DirectoryPage
├── employee/      EmployeeListPage, EmployeeProfilePage, EmployeeForm
├── profile/       profileKinds.js (khai báo 5 loại mục hồ sơ), ProfileItemsSection, ProfileView
├── department/    DepartmentPage
├── position/      PositionPage
├── org/           OrgChartPage
├── leave/         MyLeavesPage (nhân viên), LeaveReviewPage (quản trị), LeaveStatus
├── dashboard/     DashboardPage
├── company/       CompanyPage
├── role/          RolePage
└── permission/    PermissionPage
```

Trang quản lý mới: sao chép `department/DepartmentPage.jsx` hoặc `position/PositionPage.jsx` — chỉ cần khai báo cột, các ô nhập và cách đổi dữ liệu; phần tìm kiếm, phân trang, hộp thoại, xóa do `components/CrudPage.jsx` lo. Trang chỉ xem: thêm `readOnly`. Thêm một loại mục hồ sơ mới: khai báo trong `profile/profileKinds.js`.
