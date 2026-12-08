# API Contract — Hệ Thống Quản Lý Nhân Sự

Đây là "giao kèo" giữa backend và frontend. Khi đổi API: sửa file này trước → sửa backend → sửa frontend.

- Base URL: `http://localhost:8080` (máy cá nhân) hoặc địa chỉ backend trên host.
- Thử trực tiếp: Swagger UI ở `/swagger-ui.html` (bấm **Authorize**, dán access token).
- Ký hiệu: 🔓 không cần đăng nhập · 🔑 chỉ cần đăng nhập · 🛡 cần đăng nhập **và** có quyền (xem [Phân quyền](#phân-quyền)).

## Quy ước chung

### Xác thực

Gửi access token trong header: `Authorization: Bearer <accessToken>`.

- Access token (JWT) sống 15 phút. Hết hạn → API trả 401 → frontend gọi `POST /api/auth/refresh` rồi gửi lại request.
- Refresh token sống 7 ngày, **mỗi token chỉ dùng một lần**: đổi xong là nhận token mới, token cũ bị hủy.

### Định dạng lỗi

Mọi lỗi trả về cùng một dạng:

```json
{ "message": "Mã nhân viên đã tồn tại" }
```

Lỗi kiểm tra dữ liệu (400) có thêm lỗi theo từng trường để hiển thị dưới ô nhập:

```json
{
  "message": "Email không đúng định dạng; Mật khẩu phải từ 8 đến 72 ký tự",
  "errors": { "email": "Email không đúng định dạng", "password": "Mật khẩu phải từ 8 đến 72 ký tự" }
}
```

| Mã | Khi nào |
|:---|:---|
| 400 | Dữ liệu không hợp lệ, hoặc thao tác bị quy tắc nghiệp vụ chặn (ví dụ xóa chính mình) |
| 401 | Chưa đăng nhập, token sai/hết hạn, sai email hoặc mật khẩu |
| 403 | Đã đăng nhập nhưng không có quyền |
| 404 | Không tìm thấy id (kể cả id công ty/vai trò/quyền được tham chiếu trong body) |
| 409 | Trùng dữ liệu (mã nhân viên, email, tên vai trò, đường dẫn + phương thức của quyền) |

### Danh sách có phân trang

Mọi `GET` danh sách nhận các tham số:

| Tham số | Mặc định | Ghi chú |
|:---|:---|:---|
| `page` | 1 | Tính từ 1 |
| `size` | 10 | Tối đa 100 |
| `sort` | tùy danh sách | `tênTrường,asc` hoặc `tênTrường,desc`. Chỉ các trường được liệt kê ở từng API; trường khác → 400 |
| `keyword` | — | Tìm gần đúng, không phân biệt hoa thường |

và trả về:

```json
{
  "meta": { "page": 1, "pageSize": 10, "pages": 3, "total": 25 },
  "result": [ { "...": "..." } ]
}
```

### Tạo / sửa / xóa

- `POST` trả 201 kèm đối tượng vừa tạo. `PUT /{id}` trả 200 kèm đối tượng sau khi sửa. `DELETE /{id}` trả 204, không có body.
- Chuỗi rỗng hoặc toàn khoảng trắng ở trường không bắt buộc được lưu thành `null`.
- Thời điểm (`createdAt`, `updatedAt`) là ISO-8601 UTC, ví dụ `2026-11-12T13:20:53.416Z`.

---

## 1. Xác thực — `/api/auth`

| Method | Đường dẫn | | Body | Thành công | Lỗi |
|:---|:---|:---:|:---|:---|:---|
| POST | `/api/auth/login` | 🔓 | `{ email, password }` | 200, Tokens | 400, 401 |
| POST | `/api/auth/refresh` | 🔓 | `{ refreshToken }` | 200, Tokens (mới) | 401 |
| POST | `/api/auth/logout` | 🔓 | `{ refreshToken }` (có thể bỏ trống) | 204 | |
| GET | `/api/auth/me` | 🔑 | — | 200, Me | 401 |
| PUT | `/api/auth/me` | 🔑 | `{ name, age, gender, address, avatar }` | 200, User | 400 |
| POST | `/api/auth/change-password` | 🔑 | `{ currentPassword, newPassword }` | 200, Tokens (mới) | 400 |

**Tokens**

```json
{ "accessToken": "eyJ...", "refreshToken": "kq3...", "expiresIn": 900 }
```

**Me** — người đang đăng nhập và những gì họ được làm. Frontend dùng `permissions` để ẩn/hiện menu và nút.

```json
{
  "user": { "id": 1, "name": "Quản trị viên", "email": "admin@example.com", "...": "như đối tượng User" },
  "superAdmin": false,
  "permissions": [ { "method": "GET", "apiPath": "/api/employees" }, { "method": "PUT", "apiPath": "/api/employees/{id}" } ]
}
```

Ghi chú:
- Sai email hay sai mật khẩu đều trả cùng một thông báo 401.
- Đổi mật khẩu sẽ đăng xuất mọi thiết bị khác; thiết bị hiện tại nhận Tokens mới, và `user.mustChangePassword` về `false`.
- `user.mustChangePassword: true` nghĩa là tài khoản đang dùng mật khẩu tạm do quản trị viên đặt: frontend chuyển thẳng tới trang đổi mật khẩu, chưa đổi thì không vào trang khác.
- `superAdmin: true` nghĩa là có toàn quyền, không cần xét `permissions`.

## 2. Nhân viên — `/api/employees` 🛡

| Trường | Kiểu | Bắt buộc | Ghi chú |
|:---|:---|:---:|:---|
| id | number | — | Chỉ có trong response |
| employeeCode | string (≤ 20) | ✅ | Không trùng |
| fullName | string (≤ 100) | ✅ | |
| email | string (≤ 100) | ✅ | Đúng định dạng email |
| department | string (≤ 100) | ✅ | |
| position | string (≤ 100) | | |
| hireDate | string `yyyy-MM-dd` | | |

| Method | Đường dẫn | Body | Thành công | Lỗi |
|:---|:---|:---|:---|:---|
| GET | `/api/employees` | — | 200, trang Employee | |
| GET | `/api/employees/{id}` | — | 200, Employee | 404 |
| POST | `/api/employees` | Employee | 201, Employee | 400, 409 |
| PUT | `/api/employees/{id}` | Employee | 200, Employee | 400, 404, 409 |
| DELETE | `/api/employees/{id}` | — | 204 | 404 |

- `keyword` tìm trong mã, họ tên, email, phòng ban, vị trí.
- `sort`: `id` (mặc định `id,desc`), `employeeCode`, `fullName`, `email`, `department`, `position`, `hireDate`.

> **Thay đổi so với bản 1.x:** `GET /api/employees` trước đây trả mảng, nay trả dạng phân trang; mọi API nhân viên nay cần đăng nhập.

## 3. Người dùng — `/api/users` 🛡

**User (response)**

```json
{
  "id": 2, "name": "Trần Thị B", "email": "tran@example.com",
  "age": 30, "gender": "FEMALE", "address": "Hà Nội", "avatar": "/uploads/avatars/1709123456789_anh.png",
  "company": { "id": 1, "name": "Công ty TNHH Sao Mai" },
  "roles": [ { "id": 2, "name": "HR" } ],
  "mustChangePassword": false,
  "createdAt": "2026-11-12T13:20:53.416Z", "updatedAt": "2026-11-12T13:20:53.416Z"
}
```

Mật khẩu không bao giờ xuất hiện trong response. Tài khoản tạo bằng `POST /api/users` có `mustChangePassword: true` (mật khẩu gửi lên là mật khẩu tạm).

| Trường (request) | Kiểu | Tạo | Sửa | Ghi chú |
|:---|:---|:---:|:---:|:---|
| name | string (≤ 100) | ✅ | ✅ | |
| email | string (≤ 255) | ✅ | ✖ | Không trùng; lưu chữ thường; không sửa được |
| password | string (8–72) | ✅ | ✖ | Người dùng tự đổi ở `/api/auth/change-password` |
| age | number (0–150) | | | |
| gender | `MALE` \| `FEMALE` \| `OTHER` | | | |
| address | string (≤ 255) | | | |
| avatar | string (≤ 255) | | | `fileUrl` nhận từ `POST /api/files` |
| companyId | number \| null | | | |
| roleIds | number[] | | | Thay thế toàn bộ danh sách vai trò. Khi tạo mà để trống: nhận vai trò `USER` |

| Method | Đường dẫn | Thành công | Lỗi |
|:---|:---|:---|:---|
| GET | `/api/users` | 200, trang User | |
| GET | `/api/users/{id}` | 200, User | 404 |
| POST | `/api/users` | 201, User | 400, 404, 409 |
| PUT | `/api/users/{id}` | 200, User | 400, 404 |
| DELETE | `/api/users/{id}` | 204 | 400, 404 |

- `keyword` tìm trong họ tên, email. Thêm `companyId=<id>` để lọc theo công ty.
- `sort`: `id` (mặc định `id,desc`), `name`, `email`, `age`, `createdAt`.
- 400 khi: xóa chính mình; tự gỡ vai trò `SUPER_ADMIN` của mình; xóa/gỡ quyền tài khoản `SUPER_ADMIN` cuối cùng.

## 4. Công ty — `/api/companies` 🛡

| Trường | Kiểu | Bắt buộc | Ghi chú |
|:---|:---|:---:|:---|
| id, createdAt, updatedAt | | — | Chỉ có trong response |
| name | string (≤ 255) | ✅ | |
| description | string (≤ 5000) | | |
| address | string (≤ 255) | | |
| logo | string (≤ 255) | | `fileUrl` nhận từ `POST /api/files` |

Endpoints giống nhóm Nhân viên (`GET` danh sách, `GET /{id}`, `POST`, `PUT /{id}`, `DELETE /{id}`).

- `keyword` tìm trong tên, địa chỉ. `sort`: `id` (mặc định `id,desc`), `name`, `address`, `createdAt`.
- Xóa công ty **không** xóa người dùng: họ chỉ không còn thuộc công ty nào.

## 5. Vai trò — `/api/roles` 🛡

**Request:** `{ "name": "HR_MANAGER", "description": "…", "permissionIds": [1, 2, 4] }`

- `name` bắt buộc, chỉ gồm chữ không dấu, số, gạch dưới; được lưu ở dạng CHỮ HOA; không trùng.
- `permissionIds` thay thế toàn bộ danh sách quyền của vai trò.

**Response:** `{ id, name, description, permissions: [Permission], createdAt, updatedAt }`

Endpoints giống nhóm Nhân viên. `keyword` tìm trong tên, mô tả. `sort`: `id` (mặc định `id,asc`), `name`, `createdAt`.

- Xóa vai trò sẽ gỡ vai trò đó khỏi mọi người dùng (không xóa người dùng).
- Vai trò `SUPER_ADMIN` không xóa và không đổi tên được (400).

## 6. Quyền — `/api/permissions` 🛡

| Trường | Kiểu | Bắt buộc | Ghi chú |
|:---|:---|:---:|:---|
| id, createdAt, updatedAt | | — | Chỉ có trong response |
| name | string (≤ 100) | ✅ | Tên hiển thị, ví dụ "Thêm nhân viên" |
| apiPath | string (≤ 255) | ✅ | Bắt đầu bằng `/`; `{id}` khớp đúng một đoạn đường dẫn |
| method | `GET` \| `POST` \| `PUT` \| `PATCH` \| `DELETE` | ✅ | |
| module | string (≤ 100) | ✅ | Nhóm chức năng; được lưu ở dạng CHỮ HOA |

Endpoints giống nhóm Nhân viên. Cặp (`apiPath`, `method`) không được trùng (409).

- `keyword` tìm trong tên, đường dẫn, nhóm. `sort`: `id` (mặc định `id,asc`), `name`, `apiPath`, `method`, `module`, `createdAt`.
- Xóa quyền sẽ gỡ quyền đó khỏi mọi vai trò.

## 7. Tệp — `/api/files` 🔑

`POST /api/files`, `multipart/form-data`:

| Trường | Ghi chú |
|:---|:---|
| file | Ảnh `jpg`, `jpeg`, `png`, `gif`, `webp`; tối đa 5 MB |
| folder | `avatars` hoặc `logos` |

Thành công 201:

```json
{ "fileName": "1709123456789_anh.png", "folder": "avatars", "fileUrl": "/uploads/avatars/1709123456789_anh.png", "size": 204800 }
```

Lưu `fileUrl` vào `avatar` (người dùng) hoặc `logo` (công ty). Ảnh xem lại ở `GET {base URL}{fileUrl}` 🔓.
Mọi trường hợp không hợp lệ (thiếu tệp, sai đuôi, quá 5 MB, sai thư mục) trả 400.

## 8. Tổng quan — `/api/dashboard` 🛡

`GET /api/dashboard` → 200:

```json
{
  "totalEmployees": 7, "totalUsers": 2, "totalCompanies": 3, "totalRoles": 3, "totalPermissions": 29,
  "pendingLeaves": 1,
  "employeesByDepartment": [ { "name": "Phòng Kỹ thuật", "total": 3 }, { "name": "Phòng Nhân sự", "total": 2 } ]
}
```

`employeesByDepartment` xếp phòng đông nhất trước.

## 9. Phiên bản — `/api/version` 🔓

`GET /api/version` → `{ "version": "2.3.0" }`. Dùng để kiểm tra bản backend đang chạy sau khi deploy.

## 10. Nghỉ phép

Một đơn nghỉ (`LeaveResponse`):

```json
{
  "id": 1, "user": { "id": 2, "name": "Nguyễn Thị Lan", "email": "lan@example.com" },
  "type": "SICK", "startDate": "2026-12-01", "endDate": "2026-12-03", "days": 3,
  "reason": "Khám sức khỏe định kỳ", "status": "APPROVED",
  "reviewNote": "Đồng ý", "reviewedBy": { "id": 1, "name": "Quản trị viên", "email": "admin@example.com" },
  "reviewedAt": "2026-11-26T12:20:00Z", "createdAt": "2026-11-26T12:18:00Z"
}
```

- `type`: `ANNUAL` (phép năm), `SICK` (ốm), `UNPAID` (không lương). `status`: `PENDING`, `APPROVED`, `REJECTED`.
- `reviewNote`, `reviewedBy`, `reviewedAt` là `null` khi đơn còn chờ.

### 10a. Đơn của tôi — `/api/me/leaves` 🔑

Mọi tài khoản đã đăng nhập; chỉ thấy và thao tác trên đơn của chính mình.

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/me/leaves?page=&size=&sort=` | Danh sách đơn của tôi, mới nhất trước |
| GET | `/api/me/leaves/summary` | `{ "pending": 1, "approved": 2, "rejected": 0 }` |
| POST | `/api/me/leaves` | Gửi đơn: `{ type, startDate, endDate, reason }` → 201 |
| DELETE | `/api/me/leaves/{id}` | Rút đơn còn chờ duyệt → 204 |

Lỗi: ngày kết thúc trước ngày bắt đầu, ngày bắt đầu đã qua, quá 30 ngày, rút đơn đã xử lý → 400; trùng khoảng ngày với đơn chờ / đã duyệt → 409; đơn của người khác → 404.

### 10b. Duyệt đơn — `/api/leaves` 🛡

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/leaves?status=&keyword=&page=&size=&sort=` | Mọi đơn; lọc theo trạng thái, tìm theo tên / email người gửi |
| GET | `/api/leaves/{id}` | Chi tiết |
| PUT | `/api/leaves/{id}/approve` | Duyệt, body tùy chọn `{ "note": "..." }` |
| PUT | `/api/leaves/{id}/reject` | Từ chối, body tùy chọn `{ "note": "..." }` |

Duyệt đơn đã xử lý, hoặc tự duyệt đơn của chính mình → 400.

---

## Phân quyền

Mô hình: **Người dùng ↔ Vai trò ↔ Quyền**, trong đó mỗi quyền là một cặp (`method`, `apiPath`).

Với các API đánh dấu 🛡, backend lấy vai trò của người gọi từ cơ sở dữ liệu ở **mỗi request** và cho qua khi có một quyền khớp phương thức và đường dẫn. Vì vậy quản trị viên đổi quyền là có hiệu lực ngay, người dùng không cần đăng nhập lại.

Dữ liệu khởi tạo (tạo tự động lần chạy đầu, sau đó quản trị viên chỉnh tùy ý trên giao diện):

| Vai trò | Quyền |
|:---|:---|
| `SUPER_ADMIN` | Toàn quyền (kể cả API mới chưa khai báo quyền) |
| `HR` | Toàn bộ thao tác nhân viên; xem và duyệt đơn nghỉ; xem công ty, người dùng, tổng quan |
| `USER` | Chỉ `GET /api/employees` (danh bạ). Đơn nghỉ của mình và hồ sơ cá nhân dùng `/api/me/**`, `/api/auth/**` nên không cần quyền. Tài khoản quản trị viên tạo mà không chọn vai trò sẽ nhận vai trò này |

Danh mục quyền khởi tạo: 5 quyền cho mỗi nhóm `EMPLOYEE`, `USER`, `COMPANY`, `ROLE`, `PERMISSION` (xem danh sách, xem chi tiết, thêm, sửa, xóa) , 1 quyền `DASHBOARD` và 3 quyền `LEAVE` (xem danh sách, xem chi tiết, duyệt / từ chối với đường dẫn `/api/leaves/{id}/*`) — tổng cộng 29.

Giao diện: người có ít nhất một quyền quản lý (thêm nhân viên / công ty, hoặc xem đơn nghỉ, người dùng, vai trò, quyền) được vào giao diện quản trị `/admin`; còn lại chỉ dùng giao diện nhân viên `/`.
