# Database

MySQL (trên host dùng TiDB Cloud, tương thích MySQL). Cấu trúc bảng do **Flyway** quản lý: mỗi thay đổi là một file `backend/src/main/resources/db/migration/V<số>__<mô_tả>.sql`, chạy tự động khi backend khởi động. Hibernate chỉ kiểm tra entity khớp với bảng (`ddl-auto: validate`), không tự sửa bảng.

- `V1__init.sql`: 9 bảng của bản 2.1.0.
- `V2__must_change_password.sql`: thêm cột `users.must_change_password` (tài khoản đã có nhận `FALSE`).
- `V3__thu_gon_quyen_vai_tro_user.sql`: gỡ khỏi vai trò `USER` 4 quyền giao diện nhân viên không dùng (xem tổng quan, xem / xem chi tiết công ty, xem chi tiết nhân viên); `USER` chỉ còn `GET /api/employees`.
- Cơ sở dữ liệu tạo trước bản 2.1.1 (bằng `ddl-auto: update`) được đánh dấu baseline ở version 1, không chạy lại V1 và giữ nguyên dữ liệu.
- Đổi bảng: thêm file `V2__...sql` (không sửa file đã chạy), sửa entity, rồi sửa file này.

## Sơ đồ quan hệ

![ERD — 9 bảng](erd.png)

Nguồn hình: `docs/erd.mmd` (Mermaid; lệnh xuất lại ghi ở đầu file). Ký hiệu: `||` đúng một, `|o` không hoặc một, `o{` không hoặc nhiều.

| Quan hệ | Bản số | Khóa ngoại |
|:---|:---|:---|
| companies – users | 1 công ty có 0..N tài khoản; 1 tài khoản thuộc 0..1 công ty | `users.company_id` (có thể trống) |
| users – roles | N – N qua `user_role` | `user_role.user_id`, `user_role.role_id` |
| roles – permissions | N – N qua `permission_role` | `permission_role.role_id`, `permission_role.permission_id` |
| users – refresh_tokens | 1 – 0..N | `refresh_tokens.user_id` |
| users – leave_requests (người gửi) | 1 – 0..N | `leave_requests.user_id` |
| users – leave_requests (người duyệt) | 0..1 – 0..N | `leave_requests.reviewed_by` (trống khi đơn còn chờ) |
| employees | **đứng riêng**, chưa có khóa ngoại tới bảng nào | — |

`employees` hiện chưa nối với `users` và `companies`; `department`, `position` là chuỗi nhập tự do. Hình chỉ vẽ các quan hệ đang có trong code.

Dạng chữ:

```
companies 1 ──── N users N ──── M roles N ──── M permissions
                   │  │      (user_role)   (permission_role)
                   1  1
                   │  │
                   N  N
      refresh_tokens  leave_requests (user_id: người gửi, reviewed_by: người duyệt)

employees   (đứng riêng: hồ sơ nhân viên, không phải tài khoản đăng nhập)
```

- `users` là **tài khoản đăng nhập**; `employees` là **hồ sơ nhân viên** do bộ phận nhân sự quản lý. Hai bảng độc lập: không phải nhân viên nào cũng có tài khoản.
- Mọi quan hệ đều nạp `LAZY`; danh sách nạp theo lô (`default_batch_fetch_size: 50`) để tránh N+1.

## employees

| Cột | Kiểu | Ràng buộc |
|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT |
| employee_code | VARCHAR(20) | NOT NULL, UNIQUE |
| full_name | VARCHAR(100) | NOT NULL |
| email | VARCHAR(100) | NOT NULL |
| department | VARCHAR(100) | NOT NULL |
| position | VARCHAR(100) | |
| hire_date | DATE | |

## users

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| name | VARCHAR(100) | NOT NULL | |
| email | VARCHAR(255) | NOT NULL, UNIQUE | Lưu chữ thường, dùng để đăng nhập |
| password | VARCHAR(255) | NOT NULL | Băm BCrypt, không bao giờ trả ra API |
| age | INT | | |
| address | VARCHAR(255) | | |
| gender | ENUM('FEMALE','MALE','OTHER') | | |
| avatar | VARCHAR(255) | | Đường dẫn ảnh `/uploads/avatars/...` |
| company_id | BIGINT | FK → companies(id) | Có thể trống |
| must_change_password | BOOLEAN | NOT NULL, mặc định FALSE | TRUE khi quản trị viên tạo tài khoản (mật khẩu tạm); về FALSE khi người dùng đổi mật khẩu |
| created_at, updated_at | DATETIME(6) | | Hibernate tự điền |

## companies

| Cột | Kiểu | Ràng buộc |
|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT |
| name | VARCHAR(255) | NOT NULL |
| description | TEXT | |
| address | VARCHAR(255) | |
| logo | VARCHAR(255) | |
| created_at, updated_at | DATETIME(6) | |

Xóa công ty: ứng dụng đặt `users.company_id = NULL` trước rồi mới xóa.

## roles

| Cột | Kiểu | Ràng buộc |
|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT |
| name | VARCHAR(100) | NOT NULL, UNIQUE (chữ hoa) |
| description | VARCHAR(255) | |
| created_at, updated_at | DATETIME(6) | |

## permissions

| Cột | Kiểu | Ràng buộc |
|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT |
| name | VARCHAR(100) | NOT NULL |
| api_path | VARCHAR(255) | NOT NULL |
| method | VARCHAR(10) | NOT NULL |
| module | VARCHAR(100) | NOT NULL |
| created_at, updated_at | DATETIME(6) | |

UNIQUE (`api_path`, `method`) — tên ràng buộc `uk_permissions_path_method`.

## user_role, permission_role (bảng nối)

| Bảng | Cột | Ràng buộc |
|:---|:---|:---|
| user_role | user_id, role_id | PK (user_id, role_id); FK → users, roles |
| permission_role | role_id, permission_id | PK (role_id, permission_id); FK → roles, permissions |

Xóa vai trò / quyền: ứng dụng xóa các dòng nối liên quan trước rồi mới xóa bản ghi chính.

## refresh_tokens

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| token_hash | VARCHAR(64) | NOT NULL, UNIQUE | SHA-256 của refresh token; không lưu token gốc |
| user_id | BIGINT | NOT NULL, FK → users(id) | |
| expires_at | DATETIME(6) | NOT NULL, INDEX | |
| created_at | DATETIME(6) | NOT NULL | |

- Mỗi lần đổi token (`/api/auth/refresh`) xóa dòng cũ và thêm dòng mới.
- Đăng xuất xóa dòng tương ứng; đổi mật khẩu hoặc xóa người dùng xóa mọi dòng của người đó.
- Công việc định kỳ 3 giờ sáng mỗi ngày xóa các dòng đã hết hạn.

## leave_requests

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| user_id | BIGINT | NOT NULL, FK → users(id) | Người gửi đơn |
| type | ENUM('ANNUAL','SICK','UNPAID') | NOT NULL | Phép năm, ốm, không lương |
| start_date | DATE | NOT NULL | |
| end_date | DATE | NOT NULL | ≥ `start_date`, tối đa 30 ngày |
| reason | VARCHAR(500) | NOT NULL | |
| status | ENUM('APPROVED','PENDING','REJECTED') | NOT NULL | `PENDING` → `APPROVED` / `REJECTED` |
| review_note | VARCHAR(255) | | Ghi chú của người duyệt |
| reviewed_by | BIGINT | FK → users(id) | Người duyệt; trống khi còn chờ |
| reviewed_at | DATETIME(6) | | |
| created_at, updated_at | DATETIME(6) | | |

- Một người không có hai đơn chờ / đã duyệt trùng khoảng ngày (ứng dụng kiểm tra trước khi lưu).
- Xóa người dùng: ứng dụng xóa đơn của người đó và bỏ trống `reviewed_by` ở các đơn họ đã duyệt.

## Dữ liệu khởi tạo

`DatabaseSeeder` chạy mỗi lần khởi động và chỉ thêm thứ còn thiếu:

1. 29 quyền mặc định (thiếu quyền nào thêm quyền đó).
2. 3 vai trò `SUPER_ADMIN`, `HR`, `USER` (đã có thì giữ nguyên, không ghi đè quyền quản trị viên đã chỉnh). Riêng cơ sở dữ liệu nâng cấp từ 2.0.0: vai trò `HR` chưa có quyền `LEAVE` nào thì được cấp 3 quyền nghỉ phép.
3. Tài khoản quản trị đầu tiên — chỉ khi bảng `users` còn trống.
4. Nếu `SEED_SAMPLE_DATA=true`: 3 công ty và 6 nhân viên mẫu — chỉ thêm vào bảng đang trống.
