# Database

MySQL (trên host dùng TiDB Cloud, tương thích MySQL). Cấu trúc bảng do **Flyway** quản lý: mỗi thay đổi là một file `backend/src/main/resources/db/migration/V<số>__<mô_tả>.sql`, chạy tự động khi backend khởi động. Hibernate chỉ kiểm tra entity khớp với bảng (`ddl-auto: validate`), không tự sửa bảng.

- `V1__init.sql`: 9 bảng của bản 2.1.0.
- `V2__must_change_password.sql`: thêm cột `users.must_change_password` (tài khoản đã có nhận `FALSE`).
- `V3__thu_gon_quyen_vai_tro_user.sql`: gỡ khỏi vai trò `USER` 4 quyền giao diện nhân viên không dùng.
- `V4__to_chuc_va_ho_so_nhan_su.sql` (bản 2.3.0): thêm `departments`, `positions`; thêm các cột hồ sơ vào `users`; thêm 5 bảng con của hồ sơ; chuyển dữ liệu `employees` sang `users` rồi bỏ bảng `employees` và cột `users.age` (xem [Chuyển dữ liệu ở V4](#chuyển-dữ-liệu-ở-v4)).
- `V5__hop_dong.sql` (bản 2.4.0): thêm bảng `contracts`.
- `V6__cham_cong_nghi_phep.sql` (bản 2.5.0): thêm `shifts`, `holidays`, `attendances`, `leave_balances`; cột `users.shift_id`, `leave_requests.working_days`; cấp cho vai trò `MANAGER` (nếu đã có) quyền xem và duyệt đơn nghỉ.
- `V7__cai_dat_he_thong.sql`: bảng `system_settings` (`setting_key` PK, `setting_value`, `updated_at`) — cài đặt hệ thống dạng khóa – giá trị; hiện lưu chuỗi băm BCrypt của giá trị `ADMIN_RESET_PASSWORD` đã áp dụng (khóa `admin-reset:<email>`) để mỗi giá trị chỉ dùng một lần.
- `V8__quyet_dinh_nhan_su.sql` (bản 2.6.0): bảng `career_decisions`.
- `V9__luong.sql` (bản 2.7.0): bảng `payroll_periods`, `payslips`.
- `V10__khen_thuong_vi_pham.sql` (bản 2.8.0): bảng `rewards_disciplines`.
- `V11__noi_quy_thong_bao.sql` (bản 2.10.0): bảng `announcements`, `announcement_reads`.
- `V12__tai_san.sql` (bản 2.11.0): bảng `assets`, `asset_assignments`.
- `V13__anh_luu_trong_csdl.sql` (bản 2.12.0): bảng `stored_files`.
- Cơ sở dữ liệu tạo trước bản 2.1.1 (bằng `ddl-auto: update`) được đánh dấu baseline ở version 1, không chạy lại V1 và giữ nguyên dữ liệu.
- Đổi bảng: thêm file `V<số tiếp theo>__...sql` (không sửa file đã chạy), sửa entity, rồi sửa file này.
- Tiền (lương, phụ cấp, khung lương) lưu `BIGINT` theo đơn vị đồng.

## Sơ đồ quan hệ

Hình sinh từ schema thật sau migration V1–V13 (30 bảng, chỉ khóa); giải thích ký hiệu ở `docs/DESIGN_V3.md` mục 3:

![ERD tổng quan](erd-v3.png)

Ảnh chi tiết từng nhóm (đủ cột): `erd-v3-1-to-chuc-phan-quyen.png` (tổ chức, tài khoản, phân quyền, cấu hình), `erd-v3-2-ho-so-nhan-su.png`, `erd-v3-3-hop-dong-luong.png`, `erd-v3-4-cham-cong-phep.png`, `erd-v3-5-thong-bao-tai-san.png`. Nguồn: các file `.mmd` cùng tên.

ERD các giai đoạn trước (từ bản 1 bảng tới bản cuối, kèm lý do thay đổi): [`docs/erd-lich-su/`](erd-lich-su/README.md).

**Đang có trong cơ sở dữ liệu (sau V13): 30 bảng** — `stored_files` (ảnh tải lên), nhóm tổ chức và nhân sự của hình trên, `contracts`, `career_decisions`, `payroll_periods`, `payslips`, `rewards_disciplines`, `announcements`, `announcement_reads`, `assets`, `asset_assignments`, `system_settings`, nhóm chấm công – nghỉ phép (`shifts`, `holidays`, `attendances`, `leave_balances`, `leave_requests`):

| Quan hệ | Bản số | Khóa ngoại |
|:---|:---|:---|
| companies – departments | 1 – 0..N | `departments.company_id` (có thể trống) |
| departments – departments (cha – con) | 0..1 – 0..N | `departments.parent_id` |
| users – departments (trưởng phòng) | 0..1 – 0..N | `departments.manager_id` (có thể trống) |
| departments – positions | 0..1 – 0..N | `positions.department_id` (trống = vị trí dùng chung) |
| companies / departments / positions – users | 0..1 – 0..N | `users.company_id`, `users.department_id`, `users.position_id` |
| users – users (quản lý trực tiếp) | 0..1 – 0..N | `users.manager_id` |
| users – 5 bảng con hồ sơ | 1 – 0..N | `bank_accounts.user_id`, `educations.user_id`, `work_histories.user_id`, `dependents.user_id`, `emergency_contacts.user_id` |
| users – roles | N – N qua `user_role` | `user_role.user_id`, `user_role.role_id` |
| roles – permissions | N – N qua `permission_role` | `permission_role.role_id`, `permission_role.permission_id` |
| users – refresh_tokens | 1 – 0..N | `refresh_tokens.user_id` |
| users – contracts | 1 – 0..N | `contracts.user_id` |
| positions – contracts | 0..1 – 0..N | `contracts.position_id` |
| users – leave_requests | 1 – 0..N (người gửi), 0..1 – 0..N (người duyệt) | `leave_requests.user_id`, `leave_requests.reviewed_by` |
| shifts – users (ca mặc định) | 0..1 – 0..N | `users.shift_id` (trống = ca đầu tiên trong danh mục) |
| users – attendances | 1 – 0..N (mỗi người mỗi ngày tối đa 1 dòng) | `attendances.user_id` |
| shifts – attendances | 0..1 – 0..N | `attendances.shift_id` |
| users – leave_balances | 1 – 0..N (mỗi người mỗi năm 1 dòng) | `leave_balances.user_id` |

| users – career_decisions | 1 – 0..N (người được quyết định), 1 – 0..N (người đề xuất), 0..1 – 0..N (người duyệt) | `career_decisions.user_id`, `proposed_by`, `reviewed_by` |
| departments / positions – career_decisions | 0..1 – 0..N (trước và sau) | `old_department_id`, `new_department_id`, `old_position_id`, `new_position_id` |

| payroll_periods – payslips | 1 – 0..N (mỗi người mỗi kỳ một phiếu) | `payslips.period_id`, UNIQUE (`period_id`, `user_id`) |
| users – payslips | 1 – 0..N | `payslips.user_id` |
| assets – asset_assignments – users | 1 – 0..N – 1 (mỗi tài sản tối đa một dòng chưa thu hồi) | `asset_assignments.asset_id`, `user_id` |
| users – asset_assignments (người cấp) | 0..1 – 0..N | `asset_assignments.assigned_by` |
| users – announcements (người đăng) | 0..1 – 0..N | `announcements.created_by` |
| announcements – announcement_reads – users | 1 – 0..N – 1 (mỗi người một lượt đọc mỗi bài) | `announcement_reads.announcement_id`, `user_id` |
| users – rewards_disciplines | 1 – 0..N (người được ghi), 0..1 – 0..N (người ghi) | `rewards_disciplines.user_id`, `created_by` |
| users – payroll_periods (người chốt) | 0..1 – 0..N | `payroll_periods.locked_by` |

`holidays`, `system_settings` đứng riêng.

- `users` vừa là **tài khoản đăng nhập** vừa là **hồ sơ nhân viên** (lý do gộp: `DESIGN_V3.md` mục 5c). Tài khoản không có `employee_code` (ví dụ quản trị viên hệ thống) không hiện trong danh bạ.
- Mọi quan hệ đều nạp `LAZY`; danh sách nạp theo lô (`default_batch_fetch_size: 50`) để tránh N+1.

### Quy tắc toàn vẹn do ứng dụng kiểm tra

Cơ sở dữ liệu chỉ giữ khóa ngoại; các quy tắc sau nằm ở `UserService` và `DepartmentService` (có test `OrganizationConsistencyApiTest`):

- `users.company_id` lấy theo phòng ban khi phòng đã thuộc một công ty; đổi công ty của phòng thì nhân viên trong phòng chuyển theo.
- Vị trí có `department_id` chỉ gán cho nhân viên thuộc phòng đó hoặc phòng con.
- `departments.manager_id` phải là nhân viên đang làm việc thuộc chính phòng đó. Người đang là trưởng phòng không đổi phòng, không nghỉ việc được.
- Cây phòng ban không có vòng; xóa phòng chỉ khi không còn phòng con và nhân viên. Xóa vị trí chỉ khi không còn ai giữ.
- Lương trong khung lương của vị trí; `official_date ≥ start_date`; nhân viên đủ 15 tuổi.

## departments

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| code | VARCHAR(20) | NOT NULL, UNIQUE | Ví dụ `CN-PM` |
| name | VARCHAR(100) | NOT NULL | |
| description | VARCHAR(500) | | |
| parent_id | BIGINT | FK → departments(id) | Phòng cha; trống = cấp cao nhất |
| manager_id | BIGINT | FK → users(id) | Trưởng phòng; có thể trống |
| company_id | BIGINT | FK → companies(id) | |
| created_at, updated_at | DATETIME(6) | NOT NULL | |

## positions

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| code | VARCHAR(20) | NOT NULL, UNIQUE | |
| name | VARCHAR(100) | NOT NULL | |
| description | TEXT | | Mô tả công việc |
| min_salary, max_salary | BIGINT | | Khung lương (đồng) |
| department_id | BIGINT | FK → departments(id) | Trống = dùng chung cho mọi phòng |
| created_at, updated_at | DATETIME(6) | NOT NULL | |

## users

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| name | VARCHAR(100) | NOT NULL | |
| email | VARCHAR(255) | NOT NULL, UNIQUE | Lưu chữ thường, dùng để đăng nhập |
| password | VARCHAR(255) | NOT NULL | Băm BCrypt, không bao giờ trả ra API. `{disabled}`: tài khoản tạo khi chuyển dữ liệu, chưa đăng nhập được |
| must_change_password | BOOLEAN | NOT NULL, mặc định FALSE | TRUE khi mật khẩu là mật khẩu tạm |
| employee_code | VARCHAR(20) | UNIQUE | Mã nhân viên |
| gender | ENUM('FEMALE','MALE','OTHER') | | |
| date_of_birth | DATE | | |
| phone | VARCHAR(20) | | |
| address | VARCHAR(255) | | |
| avatar | VARCHAR(255) | | Đường dẫn ảnh `/api/files/{id}` (ảnh cũ trước 2.12.0: `/uploads/avatars/...`) |
| marital_status | ENUM('MARRIED','OTHER','SINGLE') | | |
| id_number, id_issue_date, id_issue_place | VARCHAR(20), DATE, VARCHAR(100) | | CCCD |
| tax_code, social_insurance_no | VARCHAR(20) | | Mã số thuế, số sổ BHXH |
| company_id | BIGINT | FK → companies(id) | |
| department_id | BIGINT | FK → departments(id) | |
| position_id | BIGINT | FK → positions(id) | |
| manager_id | BIGINT | FK → users(id) | Quản lý trực tiếp |
| shift_id | BIGINT | FK → shifts(id) | Ca làm việc mặc định; trống = ca đầu tiên trong danh mục |
| employment_type | ENUM('FULL_TIME','INTERN','PART_TIME','PROBATION') | | |
| start_date, official_date | DATE | | Ngày vào làm, ngày chính thức |
| base_salary, allowance | BIGINT | | Lương cơ bản, phụ cấp hiện hành (đồng) |
| status | ENUM('ACTIVE','ON_LEAVE','RESIGNED') | NOT NULL, mặc định ACTIVE | |
| resign_date, resign_reason | DATE, VARCHAR(500) | | Chỉ có khi `RESIGNED` |
| created_at, updated_at | DATETIME(6) | | Hibernate tự điền |

`base_salary`, `allowance`, `position_id` là giá trị **hiện hành**, chép từ hợp đồng đang hiệu lực (xem [contracts](#contracts)). Người chưa có hợp đồng (nhập hồ sơ ban đầu) thì nhập trực tiếp.

## Bảng con của hồ sơ

Mỗi bảng có `id` (PK) và `user_id` (NOT NULL, FK → users). Xóa nhân viên: ứng dụng xóa các dòng con trước.

| Bảng | Cột (in đậm: NOT NULL) |
|:---|:---|
| bank_accounts | **bank_name** VARCHAR(100), **account_number** VARCHAR(30), account_holder, branch, **is_primary** BOOLEAN |
| educations | **school** VARCHAR(150), major, degree, from_year INT, to_year INT |
| work_histories | **company_name** VARCHAR(150), position, from_date, to_date, description VARCHAR(500) |
| dependents | **full_name**, **relationship**, date_of_birth, id_number, **tax_deduction** BOOLEAN |
| emergency_contacts | **full_name**, relationship, **phone** VARCHAR(20), address |

## companies

| Cột | Kiểu | Ràng buộc |
|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT |
| name | VARCHAR(255) | NOT NULL |
| description | TEXT | |
| address | VARCHAR(255) | |
| logo | VARCHAR(255) | |
| created_at, updated_at | DATETIME(6) | |

Xóa công ty: ứng dụng đặt `users.company_id` và `departments.company_id` về NULL trước rồi mới xóa.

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
| working_days | DECIMAL(4,1) | | Số ngày làm việc của đơn (không tính thứ Bảy, Chủ nhật, ngày lễ), tính lúc gửi. Đơn có từ trước V6 được tính bù khi khởi động |
| reason | VARCHAR(500) | NOT NULL | |
| status | ENUM('APPROVED','PENDING','REJECTED') | NOT NULL | `PENDING` → `APPROVED` / `REJECTED` |
| review_note | VARCHAR(255) | | Ghi chú của người duyệt |
| reviewed_by | BIGINT | FK → users(id) | Người duyệt; trống khi còn chờ |
| reviewed_at | DATETIME(6) | | |
| created_at, updated_at | DATETIME(6) | | |

- Một người không có hai đơn chờ / đã duyệt trùng khoảng ngày (ứng dụng kiểm tra trước khi lưu).
- Xóa người dùng: ứng dụng xóa đơn của người đó và bỏ trống `reviewed_by` ở các đơn họ đã duyệt.
- Chỉ mục `(user_id, start_date, end_date)` cho kiểm tra trùng ngày và lịch nghỉ.

## leave_balances

Quỹ phép năm (bản 2.5.0). Chỉ phép năm; nghỉ ốm, không lương không trừ quỹ.

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| user_id | BIGINT | NOT NULL, FK → users(id) | |
| year | INT | NOT NULL | UNIQUE (`user_id`, `year`) |
| entitled_days | DECIMAL(4,1) | NOT NULL | Được cấp: 12 + 1 mỗi đủ 5 năm thâm niên; vào làm trong năm thì theo số tháng còn lại; Phòng nhân sự sửa được |
| used_days | DECIMAL(4,1) | NOT NULL | Đã nghỉ: luôn tính lại từ đơn phép năm đã duyệt, không sửa tay |
| created_at, updated_at | DATETIME(6) | | |

- Tạo tự động: job 1 giờ 5 sáng và lúc khởi động (cho mọi nhân viên đang làm chưa có quỹ năm nay — đầu năm và người mới vào), hoặc khi nhân viên xem phép / gửi đơn cho năm đó. Thực tập sinh và tài khoản hệ thống (không mã nhân viên, không phòng ban) không có quỹ.
- Còn lại = `entitled_days − used_days`; số ngày đang chờ duyệt tính từ đơn `PENDING` khi trả API.

## shifts

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| code | VARCHAR(20) | NOT NULL, UNIQUE | Lưu chữ hoa |
| name | VARCHAR(100) | NOT NULL | |
| start_time, end_time | TIME | NOT NULL | Kết thúc sau bắt đầu (ca không qua nửa đêm) |
| break_minutes | INT | NOT NULL | Nghỉ giữa ca |
| late_grace_minutes | INT | NOT NULL | Số phút cho phép trễ |
| created_at, updated_at | DATETIME(6) | | |

## holidays

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| holiday_date | DATE | NOT NULL, UNIQUE | Gồm cả ngày nghỉ bù |
| name | VARCHAR(100) | NOT NULL | |

## attendances

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| user_id | BIGINT | NOT NULL, FK → users(id) | UNIQUE (`user_id`, `work_date`) |
| work_date | DATE | NOT NULL | Chỉ ngày làm việc; chỉ mục riêng cho bảng công tháng |
| shift_id | BIGINT | FK → shifts(id) | Ca áp dụng hôm đó (giữ lại khi sau này đổi ca của nhân viên) |
| check_in, check_out | DATETIME(6) | | Lưu theo UTC, tính theo giờ Việt Nam |
| late_minutes, early_minutes | INT | NOT NULL | Tự tính theo ca |
| work_value | DECIMAL(3,2) | NOT NULL | 1 / 0,5 / 0 |
| note | VARCHAR(255) | | Lý do khi Phòng nhân sự thêm / sửa công |
| created_at, updated_at | DATETIME(6) | | |

- Sửa ca không tính lại các ngày đã chấm; xóa ca đã có chấm công bị chặn.
- Xóa người dùng xóa luôn chấm công và quỹ phép của người đó.

## contracts

Hợp đồng lao động (bản 2.4.0, migration `V5`).

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| contract_no | VARCHAR(30) | NOT NULL, UNIQUE | Số hợp đồng, ví dụ `HD2026-0005` |
| user_id | BIGINT | NOT NULL, FK → users(id) | |
| type | ENUM('FIXED_TERM','INDEFINITE','PROBATION') | NOT NULL | |
| position_id | BIGINT | FK → positions(id) | Chức danh trên hợp đồng; trống = giữ chức danh hiện tại |
| start_date | DATE | NOT NULL | Ngày hiệu lực |
| end_date | DATE | | Trống với hợp đồng không xác định thời hạn |
| salary, allowance | BIGINT | salary NOT NULL | Đồng |
| status | ENUM('ACTIVE','DRAFT','EXPIRED','TERMINATED') | NOT NULL | |
| signed_date, terminated_date | DATE | | |
| note | VARCHAR(500) | | Lý do chấm dứt được ghi thêm vào đây |
| applied_at | DATETIME(6) | | Lúc lương / phụ cấp / chức danh của hợp đồng được chép vào `users`; trống khi chưa tới ngày hiệu lực |
| created_at, updated_at | DATETIME(6) | NOT NULL | |

Chỉ mục: (`user_id`, `status`), (`status`, `end_date`) cho job hằng ngày và bộ lọc "sắp hết hạn".

- Mỗi nhân viên tại một thời điểm có tối đa một hợp đồng hiệu lực: ứng dụng kiểm tra khoảng [`start_date`, `terminated_date` hoặc `end_date`] không chồng nhau khi kích hoạt.
- Nhân viên có hợp đồng đã áp dụng (`applied_at` khác trống) thì `users.base_salary`, `allowance`, `position_id` không sửa tay được.
- Xóa nhân viên: ứng dụng xóa hợp đồng của người đó trước.

## career_decisions

Quyết định nhân sự (bản 2.6.0, migration `V8`).

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| decision_no | VARCHAR(30) | UNIQUE | Cấp khi duyệt: `QD<năm>-<số>` |
| user_id | BIGINT | NOT NULL, FK → users(id) | Người được quyết định |
| type | ENUM('APPOINTMENT','DEMOTION','SALARY_INCREASE','TRANSFER') | NOT NULL | |
| old_department_id, new_department_id | BIGINT | FK → departments(id) | Cũ: chụp lúc lập / duyệt; mới trống = giữ nguyên |
| old_position_id, new_position_id | BIGINT | FK → positions(id) | |
| old_salary, new_salary | BIGINT | | Đồng |
| effective_date | DATE | NOT NULL | |
| reason | VARCHAR(500) | NOT NULL | |
| status | ENUM('APPLIED','APPROVED','PENDING','REJECTED') | NOT NULL | |
| proposed_by | BIGINT | NOT NULL, FK → users(id) | |
| reviewed_by | BIGINT | FK → users(id) | |
| reviewed_at | DATETIME(6) | | |
| review_note | VARCHAR(255) | | |
| applied_at | DATETIME(6) | | Lúc đã chép vào hồ sơ |
| created_at, updated_at | DATETIME(6) | | |

- Chỉ mục `(user_id, status)` và `(status, effective_date)` (job áp dụng hằng ngày).
- Xóa người dùng: xóa quyết định về họ, bỏ trống `reviewed_by`; người đã lập quyết định cho người khác thì không xóa được (cho nghỉ việc thay vì xóa). Phòng ban, vị trí đã nằm trong quyết định (hoặc hợp đồng, với vị trí) không xóa được.
- Lương trong hồ sơ (`users.base_salary`, `position_id`, `department_id`) là bản sao của giá trị hiện hành: hợp đồng đang hiệu lực hoặc quyết định đã áp dụng gần nhất.

## payroll_periods

Kỳ lương tháng (bản 2.7.0, `V9`).

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| id | BIGINT | PK, AUTO_INCREMENT | |
| year, month | INT | NOT NULL, UNIQUE (`year`, `month`) | |
| standard_days | DECIMAL(4,1) | NOT NULL | Công chuẩn (ngày làm việc, đã trừ ngày lễ) |
| status | ENUM('DRAFT','LOCKED') | NOT NULL | |
| locked_by | BIGINT | FK → users(id) | |
| locked_at, calculated_at | DATETIME(6) | | |
| personal_deduction, dependent_deduction | BIGINT | NOT NULL | Thông số đã dùng (đồng / tháng) |
| insurance_rate, employer_insurance_rate | DECIMAL(6,4) | NOT NULL | 0,105 / 0,215 |
| insurance_salary_cap | BIGINT | NOT NULL | Mức trần lương đóng bảo hiểm |
| tax_brackets | VARCHAR(255) | NOT NULL | Biểu thuế dạng `mức trên:thuế suất,...` |
| flat_tax_rate, flat_tax_threshold | DECIMAL(6,4), BIGINT | NOT NULL | Khấu trừ cố định cho thử việc / thực tập |
| created_at, updated_at | DATETIME(6) | | |

## payslips

| Cột | Kiểu | Ghi chú |
|:---|:---|:---|
| id | BIGINT PK | |
| period_id, user_id | BIGINT NOT NULL, FK | UNIQUE (`period_id`, `user_id`); chỉ mục `user_id` |
| base_salary, allowance | BIGINT NOT NULL | Chụp từ hồ sơ lúc tính |
| standard_days, actual_days | DECIMAL(4,1) NOT NULL | Công chuẩn; công thực = công chấm + phép năm |
| insurance_allowance | BIGINT NOT NULL | Khoản bù bảo hiểm (người không thuộc diện đóng) |
| gross_salary | BIGINT NOT NULL | Lương theo công + phụ cấp + khoản bù |
| bonus, penalty | BIGINT NOT NULL | Từ khen thưởng / vi phạm (M8) |
| insurance | BIGINT NOT NULL | Bảo hiểm người lao động |
| dependents_count | INT NOT NULL | Người phụ thuộc đăng ký giảm trừ |
| tax_method | ENUM('FLAT','PROGRESSIVE') NOT NULL | |
| taxable_income, personal_income_tax, net_salary | BIGINT NOT NULL | |
| created_at, updated_at | DATETIME(6) | |

- Người đã có phiếu lương không xóa tài khoản được (giữ sổ lương); xóa người chốt kỳ thì bỏ trống `locked_by`.

## rewards_disciplines

Khen thưởng & vi phạm (bản 2.8.0, `V10`).

| Cột | Kiểu | Ghi chú |
|:---|:---|:---|
| id | BIGINT PK | |
| user_id | BIGINT NOT NULL, FK → users | Chỉ mục |
| kind | ENUM('DISCIPLINE','REWARD') NOT NULL | |
| title | VARCHAR(200) NOT NULL | |
| decision_date | DATE NOT NULL | Không sau hôm nay |
| amount | BIGINT NOT NULL | ≥ 0; thưởng hoặc bồi thường khấu trừ |
| payroll_month | CHAR(7) | `YYYY-MM`, bắt buộc khi có tiền; chỉ mục. Không phải khóa ngoại tới kỳ lương (kỳ có thể chưa lập) |
| description | VARCHAR(1000) | |
| created_by | BIGINT, FK → users | |
| created_at, updated_at | DATETIME(6) | |

- Không thêm / sửa / xóa khoản thuộc tháng lương đã chốt. Xóa người dùng xóa luôn các mục của họ; xóa người ghi thì bỏ trống `created_by`.

## stored_files

Ảnh tải lên (ảnh đại diện, logo công ty), bản 2.12.0 (`V13`). Không khóa ngoại: `users.avatar`, `companies.logo` lưu đường dẫn `/api/files/{id}`.

| Cột | Kiểu | Ghi chú |
|:---|:---|:---|
| id | BIGINT PK | |
| created_at | DATETIME(6) NOT NULL | |
| folder | VARCHAR(20) NOT NULL | `avatars` hoặc `logos` |
| file_name | VARCHAR(150) NOT NULL | Tên tệp gốc đã làm sạch |
| content_type | VARCHAR(50) NOT NULL | Xác định theo chữ ký đầu tệp (png, jpeg, gif, webp) |
| size_bytes | INT NOT NULL | ≤ 1 MB |
| file_data | MEDIUMBLOB NOT NULL | Nội dung ảnh (đã thu nhỏ ở trình duyệt, thường dưới 300 KB) |

- Đổi ảnh không xóa ảnh cũ (ít dữ liệu, chấp nhận được với quy mô hiện tại).

## assets

Tài sản cấp phát (bản 2.11.0, `V12`). Dùng chung toàn tập đoàn.

| Cột | Kiểu | Ghi chú |
|:---|:---|:---|
| id | BIGINT PK | |
| code | VARCHAR(30) NOT NULL UNIQUE | Viết hoa |
| name | VARCHAR(150) NOT NULL | |
| category | VARCHAR(50) NOT NULL | Laptop, Màn hình, Điện thoại, Thẻ… (gõ tự do) |
| serial_no | VARCHAR(100) | |
| purchase_date | DATE | Không sau hôm nay |
| purchase_value | BIGINT NOT NULL | Nguyên giá, ≥ 0 (tên cột tránh từ khóa `value`) |
| status | ENUM('ASSIGNED','AVAILABLE','BROKEN','LOST') NOT NULL | `ASSIGNED` chỉ do cấp phát đặt; chỉ mục |
| note | VARCHAR(500) | |
| created_at, updated_at | DATETIME(6) | |

## asset_assignments

Mỗi lần cấp một dòng (bản 2.11.0, `V12`).

| Cột | Kiểu | Ghi chú |
|:---|:---|:---|
| id | BIGINT PK | |
| asset_id | BIGINT NOT NULL, FK → assets | Chỉ mục |
| user_id | BIGINT NOT NULL, FK → users | Chỉ mục |
| assigned_date | DATE NOT NULL | |
| returned_date | DATE | Trống = đang giữ |
| return_condition | ENUM('BROKEN','GOOD','LOST') | Tình trạng khi thu hồi |
| note | VARCHAR(500) | Ghi chú bàn giao, thu hồi |
| assigned_by | BIGINT, FK → users | Người cấp |
| created_at, updated_at | DATETIME(6) | |

- Mỗi tài sản tại một thời điểm tối đa một dòng chưa thu hồi (kiểm tra ở ứng dụng, khóa dòng tài sản khi cấp / thu hồi). Tài sản đã có lịch sử không xóa được. Người còn giữ tài sản không cho nghỉ việc, không xóa tài khoản; xóa tài khoản đã trả hết thì xóa lịch sử cấp phát của người đó.

## announcements

Nội quy, chính sách, thông báo (bản 2.10.0, `V11`). Dùng chung toàn tập đoàn, không gắn công ty.

| Cột | Kiểu | Ghi chú |
|:---|:---|:---|
| id | BIGINT PK | |
| title | VARCHAR(200) NOT NULL | |
| content | TEXT NOT NULL | Văn bản thường, tối đa 20.000 ký tự |
| category | ENUM('NOTICE','POLICY','REGULATION') NOT NULL | |
| pinned | BOOLEAN NOT NULL | Ghim lên đầu bảng tin |
| published_at | DATETIME(6) | Trống = nháp; tương lai = hẹn giờ; chỉ mục |
| effective_date | DATE | Bắt buộc với nội quy, chính sách |
| created_by | BIGINT, FK → users | Xóa người đăng thì bỏ trống |
| created_at, updated_at | DATETIME(6) | |

## announcement_reads

Nhân viên xác nhận đã đọc (bản 2.10.0, `V11`).

| Cột | Kiểu | Ghi chú |
|:---|:---|:---|
| id | BIGINT PK | |
| announcement_id | BIGINT NOT NULL, FK → announcements | Duy nhất cùng `user_id` |
| user_id | BIGINT NOT NULL, FK → users | Chỉ mục |
| read_at | DATETIME(6) NOT NULL | |

- Sửa tiêu đề / nội dung của nội quy, chính sách đã công bố thì xóa các lượt đọc của bài đó. Xóa bài hoặc xóa người dùng xóa luôn lượt đọc liên quan.

## Chuyển dữ liệu ở V4

1. Mỗi giá trị khác nhau của `employees.department` / `employees.position` (chữ tự do cũ) thành một dòng `departments` (mã `PB001`…) / `positions` (mã `VT001`…).
2. Nhân viên có email trùng một tài khoản: ghép mã NV, phòng ban, vị trí, ngày vào làm vào tài khoản đó.
3. Nhân viên chưa có tài khoản: tạo tài khoản mới (mật khẩu `{disabled}`, vai trò `USER`); quản trị viên cấp mật khẩu tạm bằng `PUT /api/users/{id}/reset-password` thì người đó mới đăng nhập được.
4. Bỏ quyền của API `/api/employees` cũ; vai trò `HR` được cấp quyền thêm / sửa nhân sự và xem vai trò.
5. Bỏ bảng `employees` và cột `users.age` (thay bằng `date_of_birth`).

Đã chạy thử trên bản sao dữ liệu MySQL 8 và trên TiDB v8.5 (ghép email có chữ hoa / khoảng trắng, gộp tên phòng thừa khoảng trắng, bỏ email trùng, tài khoản `{disabled}` đăng nhập trả 401).

## Dữ liệu khởi tạo

`DatabaseSeeder` chạy mỗi lần khởi động và chỉ thêm thứ còn thiếu:

1. 94 quyền trong `seed/PermissionCatalog.java`; quyền mới tạo được cấp cho các vai trò mặc định theo danh mục.
2. 4 vai trò `SUPER_ADMIN`, `HR`, `MANAGER`, `USER` (đã có thì giữ nguyên, không ghi đè quyền quản trị viên đã chỉnh).
3. Tài khoản quản trị đầu tiên — chỉ khi bảng `users` còn trống.
4. Nếu `SEED_SAMPLE_DATA=true`, sau khi các bước bắt buộc (1–3, 5) đã ghi xong, các gói dữ liệu mẫu chạy lần lượt, **mỗi gói một transaction**; gói nào lỗi thì hoàn tác riêng gói đó, ghi log cảnh báo và chạy tiếp, ứng dụng vẫn khởi động. Các gói chỉ xét dữ liệu của nhân sự mẫu (email `@saomai.vn`), không dựa vào "bảng còn trống", nên chạy được trên cơ sở dữ liệu đã có dữ liệu thật, không sửa / xóa dữ liệu đó, chạy lại không thêm trùng. Gói đầu: `SampleDataSeeder` tạo 2 công ty mẫu; Công ty CP Công nghệ Sao Mai có 10 phòng ban (cây 3 cấp), 11 vị trí có khung lương, 27 nhân viên đủ hồ sơ và mục con. Mật khẩu các tài khoản mẫu lấy từ biến môi trường `SAMPLE_PASSWORD` (không đặt thì tài khoản mẫu chưa đăng nhập được, quản trị viên cấp mật khẩu tạm khi cần). Chỉ chạy khi chưa có nhân viên mẫu. **Kiểm tra trùng trước**: mã phòng ban (`BGD`, `HCNS`, `TCKT`, `KD`, `CN`, `MKT` và các phòng con), mã vị trí (`GD`, `TP`, `TN`, `CVNS`, `KTT`, `KTV`, `NVKD`, `LTV`, `KTPM`, `CVMKT`, `TTS`), mã nhân viên `NV001`–`NV027`, email `@saomai.vn`, tên 2 công ty mẫu — trùng bất kỳ cái nào thì bỏ qua cả gói (và các gói sau, vì không có nhân sự mẫu); log ghi rõ mã trùng.
5. Chưa có ca nào: tạo ca `HC` Hành chính 08:00 – 17:00 (nghỉ 60 phút, cho phép trễ 5 phút) để chấm công được ngay.
6. Nếu `SEED_SAMPLE_DATA=true` và nhân sự mẫu chưa có dòng chấm công / đơn nghỉ nào (`SampleTimeSeeder`): ngày lễ (chỉ thêm ngày chưa có) năm 2026 (gồm Tết, nghỉ bù) và các ngày lễ dương lịch cố định năm 2027 — Phòng nhân sự đối chiếu với thông báo của Nhà nước và thêm Tết âm lịch năm sau; ca sớm, ca chiều; chấm công từ đầu tháng trước tới hôm qua (đa số đúng giờ, một ít trễ, về sớm, nửa buổi, quên ra ca, vắng); 19 đơn nghỉ đủ trạng thái (đã duyệt trong năm, sắp tới, chờ duyệt, bị từ chối).
7. Nếu `SEED_SAMPLE_DATA=true` và nhân sự mẫu chưa có quyết định nào (`SampleDecisionSeeder`; số quyết định nối tiếp số lớn nhất đang có của năm): 7 quyết định — 2 tăng lương đã áp dụng (hồ sơ đổi lương theo), 1 bổ nhiệm đã duyệt chờ hiệu lực, 3 đề xuất chờ duyệt (Trưởng phòng đề xuất, nhân viên tự đề xuất), 1 bị từ chối; ngày hiệu lực sau ngày bắt đầu hợp đồng đang hiệu lực, lương trong khung vị trí.
8. Nếu `SEED_SAMPLE_DATA=true` và nhân sự mẫu chưa có khen thưởng / vi phạm nào (`SampleRewardSeeder`, chạy trước kỳ lương mẫu): 7 khen thưởng / vi phạm — thưởng và một khoản bồi thường vào lương tháng trước, thưởng tháng này, giấy khen và nhắc nhở không có tiền.
9. Nếu `SEED_SAMPLE_DATA=true` và chưa có kỳ lương tháng trước (`SamplePayrollSeeder`; kỳ lương tính cho mọi người có lương nên nhân viên thật có lương cũng có phiếu trong kỳ này, theo công thật của họ): kỳ lương tháng trước tính bằng chính nghiệp vụ tính lương từ bảng công và hồ sơ mẫu, rồi chốt.
10. Nếu `SEED_SAMPLE_DATA=true` và chưa có bài nào do nhân sự mẫu đăng (`SampleAnnouncementSeeder`): nội quy lao động (ghim, 10 người đã xác nhận đọc), chính sách công tác phí, thông báo nghỉ Tết Dương lịch, thông báo khám sức khỏe hẹn giờ, một bản nháp.
11. Nếu `SEED_SAMPLE_DATA=true` và chưa có mã tài sản mẫu nào (`SampleAssetSeeder`; mã `LT-001`…`LT-006`, `MH-001`, `MH-002`, `DT-001`, `DT-002`, `TH-001`…`TH-003`, trùng mã tài sản đang có thì bỏ qua cả gói): 13 tài sản (laptop, màn hình, điện thoại, thẻ ra vào), 8 đang cấp, có lịch sử thu hồi, một máy hỏng, một thẻ mất, 3 trong kho.
12. Nếu `SEED_SAMPLE_DATA=true` và nhân sự mẫu chưa có hợp đồng nào (số hợp đồng nối tiếp số lớn nhất đang có của năm, không trùng số thật): hợp đồng mẫu cho nhân viên mẫu (thử việc → có thời hạn → không thời hạn theo ngày vào làm; có hợp đồng sắp hết hạn, bản nháp gia hạn, hợp đồng chấm dứt sớm; thực tập sinh không có hợp đồng lao động).
