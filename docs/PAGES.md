# Pages — Danh sách trang của frontend

Toàn bộ route khai báo ở `frontend/src/App.jsx`. Ứng dụng có **2 giao diện (layout)**:

- **Giao diện nhân viên** `/` — `components/UserLayout.jsx`: thanh menu ngang trên cùng, nội dung gọn ở giữa. Mọi tài khoản đã đăng nhập.
- **Giao diện quản trị** `/admin` — `components/AdminLayout.jsx`: menu dọc bên trái. Chỉ người có quyền quản lý (`useAuth().isAdmin`: SUPER_ADMIN, HR…); người khác vào sẽ thấy trang 403.

Đăng nhập xong: quản trị viên vào `/admin`, nhân viên vào `/`. Hai giao diện có nút chuyển qua lại.

| Đường dẫn | Trang | Ai vào được | API dùng |
|:---|:---|:---|:---|
| `/login` | `auth/AuthPages.jsx` → LoginPage | Chưa đăng nhập | `POST /api/auth/login` |
| **Giao diện nhân viên** | | | |
| `/` | `portal/UserHomePage.jsx` | Đã đăng nhập | `GET /api/me/leaves/summary` |
| `/leaves` | `leave/MyLeavesPage.jsx` | Đã đăng nhập | `/api/me/leaves` |
| `/directory` | `portal/DirectoryPage.jsx` (chỉ xem) | Quyền `GET /api/employees` | `GET /api/employees` |
| `/doi-mat-khau` | `auth/FirstPasswordPage.jsx` (không có menu) | Tài khoản có `mustChangePassword` | `POST /api/auth/change-password` |
| `/profile` | `auth/ProfilePage.jsx` | Đã đăng nhập | `PUT /api/auth/me`, `POST /api/auth/change-password`, `POST /api/files` |
| **Giao diện quản trị** | | | |
| `/admin` | `dashboard/DashboardPage.jsx` | Quản trị (số liệu cần quyền `GET /api/dashboard`) | `GET /api/dashboard` |
| `/admin/employees` | `employee/EmployeePage.jsx` | Quyền `GET /api/employees` | `/api/employees` |
| `/admin/leaves` | `leave/LeaveReviewPage.jsx` | Quyền `GET /api/leaves` (duyệt cần `PUT /api/leaves/{id}/*`) | `/api/leaves` |
| `/admin/companies` | `company/CompanyPage.jsx` | Quyền `GET /api/companies` | `/api/companies`, `POST /api/files` |
| `/admin/users` | `user/UserPage.jsx` | Quyền `GET /api/users` | `/api/users`, `/api/companies`, `/api/roles`, `POST /api/files` |
| `/admin/roles` | `role/RolePage.jsx` | Quyền `GET /api/roles` | `/api/roles`, `/api/permissions` |
| `/admin/permissions` | `permission/PermissionPage.jsx` | Quyền `GET /api/permissions` | `/api/permissions` |
| `/admin/profile` | `auth/ProfilePage.jsx` | Quản trị | như `/profile` |
| còn lại | NotFoundPage (404), trong layout tương ứng | Đã đăng nhập | — |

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
├── config/        api.js (Axios, token, tự đổi token), format.js
├── components/    Dùng chung: AdminLayout, UserLayout, Button, Fields, DataTable, CrudPage, Modal, States, Toast, Avatar, ImageUpload…
├── auth/          AuthContext, Guards, AuthPages (đăng nhập, đăng ký), ProfilePage
├── portal/        Giao diện nhân viên: UserHomePage, DirectoryPage
├── leave/         MyLeavesPage (nhân viên), LeaveReviewPage (quản trị), LeaveStatus
├── dashboard/     DashboardPage
├── employee/      EmployeePage
├── company/       CompanyPage
├── user/          UserPage
├── role/          RolePage
└── permission/    PermissionPage
```

Trang quản lý mới: sao chép `employee/EmployeePage.jsx` — chỉ cần khai báo cột, các ô nhập và cách đổi dữ liệu; phần tìm kiếm, phân trang, hộp thoại, xóa do `components/CrudPage.jsx` lo. Trang chỉ xem: thêm `readOnly` (xem `portal/DirectoryPage.jsx`).
