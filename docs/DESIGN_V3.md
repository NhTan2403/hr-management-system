# Thiết kế bản 3.0 — 11 module

Thiết kế cơ sở dữ liệu và chức năng cho bản 3.0. Đây là thiết kế đích: các module được làm lần lượt theo thứ tự ở mục 6; trạng thái từng module ghi ở [PROGRESS.md](PROGRESS.md). Bản đang chạy (2.2.0) mô tả ở [DATABASE.md](DATABASE.md) và [NGHIEP_VU.md](NGHIEP_VU.md).

## 1. Thay đổi chính so với 2.2.0

- **Gộp hồ sơ nhân viên vào tài khoản:** bảng `users` là nhân viên (một người = một hồ sơ + một tài khoản). Bảng `employees` bị bỏ; dữ liệu cũ được chuyển bằng migration (mục 5).
- **Tổ chức:** phòng ban dạng cây có trưởng phòng (`departments`), vị trí công việc có khung lương (`positions`).
- **Thêm vai trò `MANAGER`** (Trưởng phòng). Vẫn giữ phân quyền động (vai trò ↔ quyền theo phương thức + đường dẫn) và bảng nối `user_role`.
- **Phạm vi dữ liệu:** người có quyền nhưng không phải Phòng nhân sự / Quản trị viên chỉ thấy và xử lý nhân viên thuộc phòng mình quản lý (kể cả phòng con) — dùng cho Trưởng phòng.
- Từ 9 bảng lên **30 bảng** (bản 2.12.0: 27 bảng theo thiết kế, thêm `system_settings` (V7), `announcement_reads` (V11) và `stored_files` (V13, ảnh tải lên)).

## 2. Tác nhân

| Tác nhân | Vai trò | Làm gì |
|:---|:---|:---|
| Nhân viên | `USER` | Trang "Của tôi": xem hồ sơ, hợp đồng, quyết định, lương, phiếu lương, phép còn lại, tài sản đang giữ; cập nhật thông tin cá nhân và bảng con; chấm công vào / ra; gửi, rút đơn nghỉ; đề xuất quyết định cho chính mình; xem danh bạ, nội quy, thông báo |
| Trưởng phòng | `MANAGER` | Như Nhân viên + duyệt đơn nghỉ của nhân viên phòng mình; đề xuất quyết định cho nhân viên phòng mình; xem hồ sơ, bảng công của phòng mình |
| Phòng nhân sự | `HR` | Tổ chức, hồ sơ, hợp đồng, duyệt quyết định, ca / ngày lễ / bảng công, số ngày phép, duyệt mọi đơn nghỉ, kỳ lương, khen thưởng / vi phạm, nội quy / thông báo, tài sản, báo cáo |
| Quản trị viên | `SUPER_ADMIN` | Toàn quyền + tài khoản, vai trò, quyền, công ty |

## 3. ERD

Ký hiệu: `||` đúng một, `|o` không hoặc một, `o{` không hoặc nhiều. `PK` khóa chính, `FK` khóa ngoại, `UK` duy nhất một cột. **Khóa duy nhất ghép nhiều cột** ghi ở cột ghi chú dạng `UK ghép (a, b)` — hai cột chỉ duy nhất khi đi cùng nhau, từng cột riêng thì được trùng.

**Hình tổng** — 30 bảng, chỉ khóa (PK, FK, UK):

![ERD tổng bản 3.0](erd-v3.png)

**Hình chi tiết** — đủ mọi cột (bảng của nhóm khác chỉ ghi khóa):

1. Tổ chức, tài khoản, phân quyền, cấu hình, ảnh — công ty, phòng ban, vị trí, nhân viên, vai trò, quyền, phiên đăng nhập, cài đặt hệ thống, ảnh tải lên.
2. Hồ sơ nhân sự — 5 bảng con của hồ sơ (ngân hàng, học vấn, kinh nghiệm, người phụ thuộc, liên hệ khẩn cấp).
3. Hợp đồng, quyết định, lương, khen thưởng — hợp đồng, quyết định, kỳ lương, phiếu lương, khen thưởng / vi phạm.
4. Chấm công, nghỉ phép — ca, ngày lễ, chấm công, quỹ phép, đơn nghỉ.
5. Nội quy – thông báo, tài sản — bài đăng, xác nhận đã đọc, tài sản, cấp phát.

![ERD chi tiết 1: Tổ chức, tài khoản, phân quyền](erd-v3-1-to-chuc-phan-quyen.png)
![ERD chi tiết 2: Hồ sơ nhân sự](erd-v3-2-ho-so-nhan-su.png)
![ERD chi tiết 3: Hợp đồng, quyết định, lương](erd-v3-3-hop-dong-luong.png)
![ERD chi tiết 4: Chấm công, nghỉ phép](erd-v3-4-cham-cong-phep.png)
![ERD chi tiết 5: Nội quy – thông báo, tài sản](erd-v3-5-thong-bao-tai-san.png)

Các hình sinh từ schema thật của cơ sở dữ liệu sau migration V1–V13 (bản 2.12.0): cột, kiểu, khóa, NOT NULL lấy từ `information_schema`, không chép từ thiết kế. Nguồn hình (Mermaid) nằm cạnh file PNG cùng tên, đuôi `.mmd`. ERD các giai đoạn trước, gồm bản đầu và bản sửa của thiết kế 3.0: [`erd-lich-su/`](erd-lich-su/README.md).

**Khóa duy nhất ghép:** `permissions (api_path, method)` · `attendances (user_id, work_date)` · `leave_balances (user_id, year)` · `payroll_periods (year, month)` · `payslips (period_id, user_id)` · `announcement_reads (announcement_id, user_id)`. Khóa chính ghép: `user_role (user_id, role_id)`, `permission_role (role_id, permission_id)`.

### Quan hệ và bản số

| Quan hệ | Bản số | Khóa ngoại |
|:---|:---|:---|
| companies – departments | 1 – 0..N (phòng thuộc công ty) | `departments.company_id` |
| departments – departments | 0..1 cha – 0..N con | `departments.parent_id` |
| departments – users (trưởng phòng) | 0..N phòng – 0..1 trưởng phòng | `departments.manager_id` |
| departments – positions | 0..1 – 0..N (vị trí thuộc phòng, không bắt buộc) | `positions.department_id` |
| companies – users | 0..1 – 0..N | `users.company_id` |
| departments – users | 0..1 – 0..N | `users.department_id` |
| positions – users | 0..1 – 0..N | `users.position_id` |
| users – users (quản lý trực tiếp) | 0..1 – 0..N | `users.manager_id` |
| shifts – users (ca mặc định) | 0..1 – 0..N | `users.shift_id` |
| users – roles | N – N | `user_role` |
| roles – permissions | N – N | `permission_role` |
| users – refresh_tokens | 1 – 0..N | `refresh_tokens.user_id` |
| users – bank_accounts / educations / work_histories / dependents / emergency_contacts | 1 – 0..N | `<bảng>.user_id` |
| users – contracts | 1 – 0..N | `contracts.user_id` |
| positions – contracts | 0..1 – 0..N | `contracts.position_id` |
| users – career_decisions (người được quyết định) | 1 – 0..N | `career_decisions.user_id` |
| users – career_decisions (người đề xuất / người duyệt) | 1 / 0..1 – 0..N | `proposed_by`, `reviewed_by` |
| departments, positions – career_decisions (trước / sau) | 0..1 – 0..N | `old_/new_department_id`, `old_/new_position_id` |
| users – attendances | 1 – 0..N (mỗi người mỗi ngày tối đa 1 dòng) | `attendances.user_id` |
| shifts – attendances | 0..1 – 0..N | `attendances.shift_id` |
| users – leave_balances | 1 – 0..N (mỗi người mỗi năm 1 dòng) | `leave_balances.user_id` |
| users – leave_requests (người gửi / người duyệt) | 1 / 0..1 – 0..N | `user_id`, `reviewed_by` |
| payroll_periods – payslips | 1 – 0..N | `payslips.period_id` |
| users – payslips | 1 – 0..N (mỗi người mỗi kỳ 1 phiếu) | `payslips.user_id` |
| users – payroll_periods (người chốt) | 0..1 – 0..N | `payroll_periods.locked_by` |
| users – rewards_disciplines (người được ghi / người ghi) | 1 / 0..1 – 0..N | `user_id`, `created_by` |
| users – announcements (người đăng) | 0..1 – 0..N | `announcements.created_by` |
| announcements – announcement_reads | 1 – 0..N | `announcement_reads.announcement_id` |
| users – announcement_reads | 1 – 0..N (mỗi người một lượt mỗi bài) | `announcement_reads.user_id` |
| assets – asset_assignments | 1 – 0..N | `asset_assignments.asset_id` |
| users – asset_assignments (người giữ / người cấp) | 1 / 0..1 – 0..N | `user_id`, `assigned_by` |

`holidays` (danh mục ngày lễ), `system_settings` (cấu hình hệ thống dạng khóa – giá trị) và `stored_files` (ảnh tải lên; `users.avatar`, `companies.logo` lưu đường dẫn tới ảnh) đứng riêng, không có khóa ngoại.

## 4. Bảng và cột

Quy ước chung: `id BIGINT` khóa chính tự tăng; `created_at`, `updated_at DATETIME(6)` ở các bảng danh mục / nghiệp vụ (ghi "(+ thời điểm)"). **Tiền là `BIGINT` (đồng, không có phần lẻ).** Số ngày (công, phép) là `DECIMAL(4,1)`. Kiểu `ENUM` liệt kê giá trị. Cột `users.password` lưu chuỗi băm BCrypt (tên cột giữ từ bản cũ).

### Đối chiếu tên thực thể

| Bảng | Thực thể | Module |
|:---|:---|:--:|
| companies | CONGTY | M1 |
| departments | PHONGBAN | M1 |
| positions | VITRI | M1 |
| users | NHANVIEN (hồ sơ + tài khoản) | M2 |
| roles, permissions, user_role, permission_role | VAITRO, QUYEN | — |
| refresh_tokens | PHIENDANGNHAP | — |
| bank_accounts | TAIKHOANNGANHANG | M2 |
| educations | HOCVAN | M2 |
| work_histories | LICHSULAMVIEC | M2 |
| dependents | NGUOIPHUTHUOC | M2 |
| emergency_contacts | LIENHEKHANCAP | M2 |
| contracts | HOPDONG | M3 |
| career_decisions | QUYETDINH | M4 |
| shifts | CALAMVIEC | M5 |
| holidays | NGAYLE | M5 |
| attendances | CHAMCONG | M5 |
| leave_balances | QUYPHEP | M6 |
| leave_requests | DONNGHIPHEP | M6 |
| payroll_periods | KYLUONG | M7 |
| payslips | PHIEULUONG | M7 |
| rewards_disciplines | KHENTHUONG_KYLUAT | M8 |
| announcements | THONGBAO | M9 |
| announcement_reads | XACNHAN_DADOC | M9 |
| assets | TAISAN | M11 |
| asset_assignments | CAPPHAT_TAISAN | M11 |
| system_settings | CAIDAT_HETHONG | — |
| stored_files | TEP_ANH | — |

### M1 — Tổ chức

**companies** (giữ nguyên) — `name` NOT NULL, `description` TEXT, `address`, `logo` (+ thời điểm).

**departments**

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| code | VARCHAR(20) | NOT NULL, UNIQUE | Mã phòng, ví dụ `PB-KT` |
| name | VARCHAR(100) | NOT NULL | |
| description | VARCHAR(500) | | |
| parent_id | BIGINT | FK → departments | Phòng cha; trống = phòng cấp cao nhất |
| manager_id | BIGINT | FK → users | Trưởng phòng |
| company_id | BIGINT | FK → companies | |
| (+ thời điểm) | | | |

**positions**

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| code | VARCHAR(20) | NOT NULL, UNIQUE | |
| name | VARCHAR(100) | NOT NULL | |
| description | TEXT | | Mục tiêu, yêu cầu |
| min_salary, max_salary | BIGINT | | Khung lương; `min_salary ≤ max_salary` |
| department_id | BIGINT | FK → departments | Không bắt buộc |
| (+ thời điểm) | | | |

### M2 — Hồ sơ nhân sự

**users** — cột cũ giữ: `name`, `email` (UNIQUE), `password`, `gender`, `address`, `avatar`, `company_id`, `must_change_password`. Bỏ `age` (tính từ `date_of_birth`). Thêm:

| Nhóm | Cột | Kiểu | Ghi chú |
|:---|:---|:---|:---|
| Công việc | employee_code | VARCHAR(20) UNIQUE | Mã nhân viên (trống với tài khoản hệ thống) |
| | department_id | FK → departments | |
| | position_id | FK → positions | Chức danh |
| | manager_id | FK → users | Quản lý trực tiếp |
| | employment_type | ENUM(FULL_TIME, PART_TIME, PROBATION, INTERN) | Loại nhân sự |
| | start_date | DATE | Ngày bắt đầu (tính thâm niên, phép) |
| | official_date | DATE | Ngày chính thức |
| | shift_id | FK → shifts | Ca làm việc mặc định |
| Lương | base_salary | BIGINT | **Bản sao** lương hiện hành (xem mục 5a) |
| | allowance | BIGINT | **Bản sao** phụ cấp hiện hành / tháng |
| Cá nhân | phone | VARCHAR(20) | |
| | date_of_birth | DATE | |
| | id_number | VARCHAR(20) | CCCD |
| | id_issue_date, id_issue_place | DATE, VARCHAR(100) | |
| | marital_status | ENUM(SINGLE, MARRIED, OTHER) | |
| Thuế & BH | tax_code | VARCHAR(20) | Mã số thuế |
| | social_insurance_no | VARCHAR(20) | Số sổ BHXH |
| Tình trạng | status | ENUM(ACTIVE, ON_LEAVE, RESIGNED) NOT NULL, mặc định ACTIVE | Đang làm / tạm nghỉ / đã nghỉ |
| | resign_date | DATE | |
| | resign_reason | VARCHAR(500) | |

Thâm niên tự tính từ `start_date` (x năm y tháng z ngày), không lưu. Tài khoản `RESIGNED` không đăng nhập được.

**Bảng con của hồ sơ** (đều có `user_id` NOT NULL → users, xóa người thì xóa theo):

| Bảng | Cột |
|:---|:---|
| bank_accounts | bank_name NOT NULL, account_number NOT NULL, account_holder, branch, is_primary BOOLEAN |
| educations | school NOT NULL, major, degree (VARCHAR: Trung cấp / Cao đẳng / Đại học / Thạc sĩ…), from_year INT, to_year INT |
| work_histories | company_name NOT NULL, position, from_date, to_date, description |
| dependents | full_name NOT NULL, relationship NOT NULL, date_of_birth, id_number, tax_deduction BOOLEAN (đăng ký giảm trừ gia cảnh) |
| emergency_contacts | full_name NOT NULL, relationship, phone NOT NULL, address |

### M3 — Hợp đồng

**contracts**

| Cột | Kiểu | Ràng buộc | Ghi chú |
|:---|:---|:---|:---|
| contract_no | VARCHAR(30) | NOT NULL, UNIQUE | Số hợp đồng |
| user_id | BIGINT | NOT NULL, FK → users | |
| type | ENUM(PROBATION, FIXED_TERM, INDEFINITE) | NOT NULL | Thử việc / xác định thời hạn / không thời hạn |
| position_id | BIGINT | FK → positions | Chức danh ghi trên hợp đồng |
| start_date | DATE | NOT NULL | Ngày hiệu lực |
| end_date | DATE | | Bắt buộc với PROBATION, FIXED_TERM; trống với INDEFINITE |
| salary | BIGINT | NOT NULL | Lương hợp đồng |
| allowance | BIGINT | | |
| status | ENUM(DRAFT, ACTIVE, EXPIRED, TERMINATED) | NOT NULL | |
| signed_date | DATE | | |
| terminated_date | DATE | | |
| note | VARCHAR(500) | | |
| applied_at | DATETIME | | Lúc lương / chức danh của hợp đồng được chép vào hồ sơ (thêm khi làm M3) |
| (+ thời điểm) | | | |

### M4 — Phát triển sự nghiệp

**career_decisions**

| Cột | Kiểu | Ghi chú |
|:---|:---|:---|
| decision_no | VARCHAR(30) UNIQUE | Số quyết định, cấp khi duyệt |
| user_id | FK → users, NOT NULL | Người được quyết định |
| type | ENUM(APPOINTMENT, SALARY_INCREASE, TRANSFER, DEMOTION) NOT NULL | Bổ nhiệm / tăng lương / điều chuyển / giáng chức |
| old_department_id, new_department_id | FK → departments | Chụp lại lúc tạo / giá trị mới |
| old_position_id, new_position_id | FK → positions | |
| old_salary, new_salary | BIGINT | |
| effective_date | DATE NOT NULL | Ngày hiệu lực |
| reason | VARCHAR(500) NOT NULL | |
| status | ENUM(PENDING, APPROVED, REJECTED, APPLIED) NOT NULL | |
| proposed_by | FK → users, NOT NULL | |
| reviewed_by, reviewed_at, review_note | FK → users, DATETIME, VARCHAR(255) | |
| applied_at | DATETIME | Thời điểm đã cập nhật vào hồ sơ |
| (+ thời điểm) | | |

### M5 — Chấm công

**shifts** — `code` UNIQUE, `name`, `start_time TIME`, `end_time TIME`, `break_minutes INT`, `late_grace_minutes INT` (cho phép trễ), (+ thời điểm). Làm thứ Hai – thứ Sáu.

**holidays** — `holiday_date DATE` UNIQUE, `name`.

**attendances**

| Cột | Kiểu | Ghi chú |
|:---|:---|:---|
| user_id | FK → users, NOT NULL | UNIQUE (`user_id`, `work_date`) |
| work_date | DATE NOT NULL | |
| shift_id | FK → shifts | Ca áp dụng hôm đó |
| check_in, check_out | DATETIME | |
| late_minutes, early_minutes | INT | Tự tính theo ca |
| work_value | DECIMAL(3,2) | Công của ngày: 1 / 0,5 / 0 |
| note | VARCHAR(255) | HR sửa công ghi lý do |

### M6 — Nghỉ phép

**leave_balances** — `user_id` FK, `year INT`, `entitled_days DECIMAL(4,1)` (12 + thâm niên), `used_days DECIMAL(4,1)`; UNIQUE (`user_id`, `year`); (+ thời điểm). Còn lại = entitled − used.

**leave_requests** (giữ, thêm cột) — thêm `working_days DECIMAL(4,1)`: số ngày làm việc của đơn, không tính thứ Bảy, Chủ nhật, ngày lễ.

### M7 — Lương

**payroll_periods** — `year`, `month` (UNIQUE cùng nhau), `standard_days DECIMAL(4,1)` (ngày công chuẩn = ngày làm việc trong tháng trừ ngày lễ), `status ENUM(DRAFT, LOCKED)`, `locked_by` FK → users, `locked_at`, (+ thời điểm).

**payslips**

| Cột | Ghi chú |
|:---|:---|
| period_id FK, user_id FK | UNIQUE (`period_id`, `user_id`) |
| base_salary, allowance | Chụp từ hồ sơ lúc tính |
| standard_days, actual_days | Công chuẩn (đã trừ ngày lễ); công thực = công chấm + phép năm được duyệt (bản cài đặt không cộng ngày lễ, xem PROGRESS nhật ký 09/12) |
| gross_salary | base_salary × actual_days / standard_days + allowance |
| bonus, penalty | Tổng khen thưởng / vi phạm có tiền trong tháng (M8) |
| insurance | 10,5% × base_salary (BHXH 8% + BHYT 1,5% + BHTN 1%) |
| dependents_count | Số người phụ thuộc đăng ký giảm trừ |
| taxable_income | gross + bonus − penalty − insurance − giảm trừ bản thân − giảm trừ người phụ thuộc × số người (không âm) |
| personal_income_tax | Biểu lũy tiến từng phần |
| net_salary | gross + bonus − penalty − insurance − thuế |

Mức giảm trừ gia cảnh và biểu thuế đặt trong cấu hình (`application.yml`), không viết cứng trong code.

### M8 — Khen thưởng & vi phạm

**rewards_disciplines** — `user_id` FK, `kind ENUM(REWARD, DISCIPLINE)`, `title`, `decision_date DATE`, `amount BIGINT` (0 nếu không có tiền), `payroll_month CHAR(7)` (`YYYY-MM` — tháng đưa vào lương), `description`, `created_by` FK → users, (+ thời điểm).

### M9 — Nội quy, chính sách, thông báo

**announcements** — `title` NOT NULL, `content TEXT`, `category ENUM(REGULATION, POLICY, NOTICE)`, `pinned BOOLEAN`, `published_at DATETIME` (trống = nháp, tương lai = hẹn giờ), `effective_date DATE` (nội quy, chính sách), `created_by` FK → users, (+ thời điểm).

**announcement_reads** (thêm khi làm, V11) — `announcement_id` FK, `user_id` FK, `read_at DATETIME`; duy nhất (`announcement_id`, `user_id`). Ghi nhận nhân viên đã đọc nội quy / thông báo.

### M11 — Tài sản cấp phát

**assets** — `code` UNIQUE, `name`, `category` (Laptop, Điện thoại, Thẻ…), `serial_no`, `purchase_date`, `purchase_value BIGINT` (nguyên giá; thiết kế ban đầu đặt tên `value`, đổi vì trùng từ khóa), `status ENUM(AVAILABLE, ASSIGNED, BROKEN, LOST)`, `note`, (+ thời điểm).

**asset_assignments** — `asset_id` FK, `user_id` FK, `assigned_date DATE NOT NULL`, `returned_date DATE`, `return_condition ENUM(GOOD, BROKEN, LOST)`, `note`, `assigned_by` FK → users, (+ thời điểm). Mỗi tài sản tại một thời điểm có tối đa một dòng chưa thu hồi.

### Giữ nguyên

`roles`, `permissions`, `user_role`, `permission_role`, `refresh_tokens` như bản 2.2.0.

**system_settings** (thêm khi làm, V7) — `setting_key VARCHAR(100)` PK, `setting_value VARCHAR(255)` NOT NULL, `updated_at`. Cấu hình hệ thống dạng khóa – giá trị; hiện dùng để mỗi giá trị đặt lại mật khẩu quản trị chỉ áp dụng một lần (lưu chuỗi băm).

## 5a. Quy tắc toàn vẹn dữ liệu

**Nguồn của lương và chức danh.** Lương, phụ cấp và chức danh xuất hiện ở ba nơi: hợp đồng (`contracts`), quyết định (`career_decisions`) và hồ sơ (`users`). Quy ước:

- Lương / phụ cấp / chức danh **hiện hành** = của hợp đồng đang ACTIVE, hoặc của quyết định APPLIED gần nhất có ngày hiệu lực sau ngày bắt đầu hợp đồng đó.
- `users.base_salary`, `users.allowance`, `users.position_id` chỉ là **bản sao** của giá trị hiện hành để danh sách và kỳ lương đọc nhanh; hệ thống tự cập nhật khi hợp đồng được kích hoạt hoặc quyết định được áp dụng.
- Từ khi có module Hợp đồng (M3), **không sửa tay** ba cột này trên form hồ sơ: muốn đổi thì lập hợp đồng mới hoặc quyết định. Trước đó, khi nhập hồ sơ ban đầu, mới nhập trực tiếp.

**Công ty – phòng ban – vị trí – trưởng phòng phải khớp nhau** (kiểm tra khi lưu, có test):

- Nhân viên thuộc phòng ban có gắn công ty thì `users.company_id` **lấy theo công ty của phòng ban**, không nhập tay. Chỉ người chưa có phòng ban, hoặc phòng ban chưa gắn công ty, mới chọn công ty trực tiếp.
- Vị trí gắn với một phòng ban (`positions.department_id` khác rỗng) chỉ giao cho nhân viên thuộc phòng ban đó hoặc phòng con của nó. Vị trí không gắn phòng ban là vị trí dùng chung.
- Trưởng phòng (`departments.manager_id`) phải là nhân viên chưa nghỉ việc, **thuộc chính phòng đó**. Nhân viên đang là trưởng phòng thì không chuyển sang phòng khác hoặc cho nghỉ việc được, phải đổi trưởng phòng trước.

**Vòng khóa ngoại `departments` ↔ `users`.** `users.department_id` trỏ tới phòng ban, `departments.manager_id` trỏ ngược về nhân viên. Cả hai cột đều cho phép NULL nên không bị kẹt: tạo phòng ban trước (chưa có trưởng phòng) → thêm hoặc chuyển nhân viên vào phòng → gán trưởng phòng sau.

## 5b. Giả định

- **Dùng chung toàn tập đoàn:** ca làm việc, ngày lễ, kỳ lương, nội quy / thông báo, tài sản không gắn với công ty thành viên nên không có `company_id`. Một kỳ lương tính cho mọi nhân viên của tập đoàn.
- **Quỹ phép chỉ cho phép năm:** `leave_balances` chỉ quản lý phép năm. Nghỉ ốm và nghỉ không lương vẫn gửi, duyệt bình thường nhưng không trừ quỹ.
- **`rewards_disciplines.payroll_month` dạng `YYYY-MM`** (không phải khóa ngoại tới `payroll_periods`): lúc ghi thưởng / phạt, kỳ lương tháng đó có thể chưa được tạo. Khi tính phiếu lương, hệ thống lấy các khoản có `payroll_month` trùng tháng của kỳ.
- Tuần làm việc thứ Hai – thứ Sáu; thứ Bảy, Chủ nhật và ngày lễ không tính công, không trừ phép.

## 5c. Quyết định thiết kế

| Quyết định | Lý do |
|:---|:---|
| **Gộp hồ sơ nhân viên và tài khoản vào một bảng `users`**, không tách lại `users` / `employees` | Bản 2.x tách đôi khiến một người nhập hai lần, họ tên / email lệch nhau, đơn nghỉ không biết phòng ban. Dữ liệu nhạy cảm (CCCD, mã số thuế, số BHXH, lương) được bảo vệ bằng phân quyền: chỉ Phòng nhân sự / Quản trị viên và chính chủ xem được; Trưởng phòng xem hồ sơ phòng mình nhưng không thấy lương; danh bạ chỉ có thông tin liên lạc |
| Giữ tên cột `users.password`, không đổi thành `password_hash` | Cột có từ bản 1; nội dung luôn là chuỗi băm BCrypt và không bao giờ trả ra API. Đổi tên chỉ tốn một migration mà không thêm an toàn |
| Giữ bảng nối `user_role` (một người nhiều vai trò) | Phân quyền động đang dựa trên nó; Trưởng phòng Nhân sự cần cả `HR` và `MANAGER` |
| Tiền lưu `BIGINT` (đồng) | Tiền Việt không có phần lẻ; tránh lệch kiểu khi Hibernate kiểm tra bảng |
| Phạm vi "toàn bộ nhân sự" = có quyền `POST /api/users` (tạo hồ sơ) | Trưởng phòng cũng có quyền `GET /api/users` (bị giới hạn theo phòng) nên không dùng quyền xem để phân biệt |
| Phòng nhân sự chỉ gán được vai trò `USER`, `MANAGER` | Tránh tự nâng quyền; vai trò khác chỉ Quản trị viên gán |
| Đổi tình trạng làm việc qua một API `PUT /api/users/{id}/status` | Một chỗ cho đang làm / tạm nghỉ / nghỉ việc / quay lại làm |
| Tự tạo bảng lịch sử Flyway cho cơ sở dữ liệu cũ | `baseline-on-migrate` của Flyway dùng `CREATE TABLE ... SELECT`, TiDB không hỗ trợ |

## 5. Chuyển dữ liệu cũ (migration)

Chạy bằng Flyway, câu SQL dùng được trên MySQL 8 và TiDB (không dùng `CREATE TABLE ... SELECT`):

1. Tạo `departments` từ các giá trị khác nhau của `employees.department`; tạo `positions` từ `employees.position`.
2. Với mỗi dòng `employees`: nếu đã có `users` cùng email → ghép (điền mã NV, phòng ban, vị trí, ngày bắt đầu); nếu chưa có → tạo `users` mới, vai trò `USER`, mật khẩu không dùng được (quản trị viên đặt mật khẩu tạm khi cần cấp đăng nhập), `must_change_password = TRUE`.
3. `users.age` không chuyển được sang ngày sinh nên bị bỏ.
4. Xóa bảng `employees` sau khi chuyển. Danh bạ và các API `/api/employees` chuyển sang đọc `users`.

## 6. Đặc tả từng module

Thứ tự làm: M2 + M1 → M3 → M6 + M5 → M4 → M7 → M8 → M10 → M9 → M11.

### M1 — Tổ chức
- **Chức năng:** CRUD phòng ban (chọn phòng cha, trưởng phòng, công ty); CRUD vị trí (khung lương); sơ đồ tổ chức dạng cây (phòng → phòng con, trưởng phòng, số nhân viên).
- **Ai làm:** HR, Quản trị viên. Mọi người xem được sơ đồ tổ chức.
- **Quy tắc:** mã phòng / mã vị trí không trùng; phòng cha không được là chính nó hoặc phòng con của nó (không tạo vòng); không xóa phòng còn nhân viên hoặc còn phòng con; `min_salary ≤ max_salary`.

### M2 — Hồ sơ nhân sự
- **Chức năng:** danh sách nhân sự lọc theo tình trạng, phòng ban, loại, tìm kiếm; các tab cột Tổng quan / Lương / Thuế–BH / Phép / Cá nhân; cột thâm niên. Profile nhiều tab: cá nhân, công việc, thuế & BH, bảng con, hợp đồng, quyết định, lương, phép, khen thưởng / vi phạm, tài sản. Cho nghỉ việc (ngày, lý do). Quản trị viên đặt lại mật khẩu tạm. Trang "Của tôi" cho nhân viên.
- **Ai làm:** HR, Quản trị viên quản lý mọi hồ sơ; Trưởng phòng xem hồ sơ phòng mình; Nhân viên xem hồ sơ của mình, tự sửa thông tin cá nhân và bảng con (không sửa được công việc, lương).
- **Trạng thái:** ACTIVE → ON_LEAVE ↔ ACTIVE; ACTIVE / ON_LEAVE → RESIGNED.
- **Quy tắc:** email, mã NV không trùng; quản lý trực tiếp không phải chính mình; nhân viên RESIGNED không đăng nhập được, phải có ngày và lý do nghỉ.

### M3 — Hợp đồng
- **Chức năng:** CRUD hợp đồng; lọc thử việc / còn hiệu lực / sắp hết hạn (≤ 30 ngày) / hết hạn; thống kê nhân sự chưa có hợp đồng hiệu lực; in hợp đồng ra PDF từ mẫu; nhân viên xem hợp đồng của mình.
- **Ai làm:** HR.
- **Trạng thái:** DRAFT → ACTIVE → EXPIRED (job hằng ngày khi qua `end_date`) hoặc TERMINATED (chấm dứt sớm).
- **Quy tắc:** số hợp đồng không trùng; PROBATION / FIXED_TERM phải có ngày hết hạn sau ngày hiệu lực; một người tại một thời điểm có tối đa một hợp đồng ACTIVE; kích hoạt hợp đồng thì cập nhật `users.base_salary`, `position_id` theo hợp đồng; lương nằm trong khung của vị trí (nếu vị trí có khung).

### M4 — Phát triển sự nghiệp
- **Chức năng:** tạo đề xuất quyết định (bổ nhiệm, tăng lương, điều chuyển, giáng chức); duyệt / từ chối; danh sách theo trạng thái; lịch sử quyết định và biểu đồ lương theo thời gian trên profile.
- **Ai làm:** Nhân viên đề xuất cho chính mình; Trưởng phòng đề xuất cho nhân viên phòng mình; HR đề xuất cho bất kỳ ai và duyệt.
- **Trạng thái:** PENDING → APPROVED → APPLIED; PENDING → REJECTED. Duyệt mà ngày hiệu lực ≤ hôm nay thì áp dụng ngay; còn lại job hằng ngày áp dụng khi tới ngày.
- **Quy tắc:** lương mới nằm trong khung lương của vị trí mới; tăng lương thì lương mới > lương cũ, giáng chức thì vị trí / lương mới thấp hơn; không tự duyệt quyết định của chính mình; một người không có hai quyết định PENDING cùng loại; áp dụng = cập nhật phòng ban, vị trí, `base_salary` trong hồ sơ.

### M5 — Chấm công
- **Chức năng:** CRUD ca làm việc, ngày lễ; nhân viên bấm Vào ca / Ra ca trên web; bảng công tháng (người × ngày, tổng công, số lần trễ / sớm); HR sửa công kèm ghi chú; xuất Excel.
- **Ai làm:** Nhân viên chấm công của mình; Trưởng phòng xem bảng công phòng mình; HR quản lý ca, ngày lễ, bảng công.
- **Quy tắc:** mỗi người mỗi ngày một dòng; ra ca phải sau vào ca; trễ = giờ vào − (giờ bắt đầu ca + cho phép trễ); sớm = giờ kết thúc ca − giờ ra; công 1 nếu có vào và ra đủ, 0,5 nếu thiếu một nửa ca, 0 nếu không chấm; không tính thứ Bảy, Chủ nhật, ngày lễ.

### M6 — Nghỉ phép
- **Chức năng:** giữ gửi / rút / duyệt đơn; số ngày phép năm từng người (cấp đầu năm hoặc khi vào làm); trang phép của tôi (được cấp, đã dùng, còn lại); lịch nghỉ của phòng.
- **Ai làm:** Nhân viên gửi đơn; Trưởng phòng duyệt đơn của phòng mình; HR duyệt mọi đơn, chỉnh số ngày phép.
- **Quy tắc:** phép năm = 12 ngày + 1 ngày cho mỗi đủ 5 năm thâm niên, người vào giữa năm tính theo số tháng còn lại; số ngày của đơn không tính thứ Bảy, Chủ nhật, ngày lễ; đơn phép năm không vượt số ngày còn lại; duyệt đơn phép năm thì trừ phép, nghỉ ốm / không lương không trừ; giữ các quy tắc cũ (không nghỉ ngày đã qua, tối đa 30 ngày, không trùng ngày, không tự duyệt).

### M7 — Lương
- **Chức năng:** tạo kỳ lương tháng → hệ thống tính phiếu lương cho mọi nhân viên đang làm; tính lại khi còn nháp; chốt kỳ; xem tổng chi phí, tổng thực lĩnh, số người; phiếu lương từng người; nhân viên xem phiếu lương của mình; xuất Excel.
- **Ai làm:** HR.
- **Trạng thái:** DRAFT → LOCKED (đã chốt không sửa, không tính lại).
- **Công thức:** thu nhập theo công = lương × công thực / công chuẩn; tổng thu nhập = thu nhập theo công + phụ cấp + thưởng − phạt; bảo hiểm = 10,5% × lương; thu nhập tính thuế = tổng thu nhập − bảo hiểm − giảm trừ bản thân − giảm trừ người phụ thuộc × số người (không âm); thuế TNCN theo biểu lũy tiến từng phần; thực lĩnh = tổng thu nhập − bảo hiểm − thuế.
- **Quy tắc:** mỗi tháng một kỳ; mỗi người mỗi kỳ một phiếu; chỉ tính cho nhân viên ACTIVE / ON_LEAVE có lương.

### M8 — Khen thưởng & vi phạm
- **Chức năng:** ghi khen thưởng / vi phạm vào hồ sơ; khoản có tiền đưa vào kỳ lương của tháng ghi ở `payroll_month`; danh sách lọc theo loại, tháng.
- **Ai làm:** HR. Nhân viên xem của mình trên trang "Của tôi".
- **Quy tắc:** số tiền ≥ 0; không sửa / xóa khoản đã nằm trong kỳ lương đã chốt.

### M9 — Nội quy, chính sách, thông báo
- **Chức năng:** đăng / sửa / xóa nội quy, chính sách, thông báo; ghim; nhân viên xem trên trang chủ.
- **Ai làm:** HR đăng; mọi người xem.

### M10 — Báo cáo
- **Chức năng (chỉ đọc, biểu đồ + bảng, xuất Excel):** chi phí lương theo tháng cắt theo phòng ban / công ty / loại nhân sự; nhân sự theo phòng ban, độ tuổi, loại; biến động vào mới / nghỉ việc theo tháng; hợp đồng sắp hết hạn; tỷ lệ đi trễ.
- **Ai làm:** HR, Quản trị viên.

### M11 — Tài sản cấp phát
- **Chức năng:** CRUD tài sản; cấp cho nhân viên; thu hồi; lịch sử cấp phát; hiện trên profile.
- **Ai làm:** HR.
- **Quy tắc:** chỉ cấp tài sản AVAILABLE; cấp thì chuyển ASSIGNED, thu hồi thì về AVAILABLE; nhân viên nghỉ việc phải thu hồi hết tài sản trước.

## 7. Phân quyền

### Phạm vi dữ liệu
- **Toàn bộ:** `SUPER_ADMIN`, và vai trò có quyền tạo hồ sơ `POST /api/users` (HR).
- **Theo phòng:** người khác có quyền quản lý (Trưởng phòng) chỉ thấy / xử lý nhân viên thuộc các phòng mình làm trưởng phòng, kể cả phòng con, và nhân viên nhận mình là quản lý trực tiếp. Không thấy lương.
- **Của tôi:** API `/api/me/**` chỉ cần đăng nhập, luôn là dữ liệu của chính người gọi.

### Danh mục quyền (thêm mới; giữ các quyền cũ)

| Module | Quyền (phương thức + đường dẫn) | USER | MANAGER | HR |
|:---|:---|:--:|:--:|:--:|
| M1 | `GET /api/departments`, `GET /api/departments/{id}`, `GET /api/positions`, `GET /api/positions/{id}` | ✔ | ✔ | ✔ |
| M1 | `POST`, `PUT /{id}`, `DELETE /{id}` cho `/api/departments`, `/api/positions` | | | ✔ |
| M2 | `GET /api/users`, `GET /api/users/{id}` (phạm vi theo phòng với MANAGER) | | ✔ | ✔ |
| M2 | `POST /api/users`, `PUT /api/users/{id}`, `PUT /api/users/{id}/status`, `PUT /api/users/{id}/reset-password` | | | ✔ |
| M2 | `GET`, `POST /api/users/{id}/*`, `PUT`, `DELETE /api/users/{id}/*/{subId}` (bảng con) | | | ✔ |
| M2 | `GET /api/directory` (danh bạ) | ✔ | ✔ | ✔ |
| M3 | `GET`, `POST`, `PUT /{id}`, `DELETE /{id}` `/api/contracts`; `PUT /api/contracts/{id}/*` (kích hoạt, chấm dứt). Bản in / PDF dựng ở giao diện | | | ✔ |
| M4 | `GET /api/decisions`, `GET /api/decisions/{id}` (cả `/stats`), `POST /api/decisions` | | ✔ | ✔ |
| M4 | `PUT /api/decisions/{id}/*` (duyệt / từ chối) | | | ✔ |
| M5 | `GET /api/attendances` (bảng công) | | ✔ | ✔ |
| M5 | `POST /api/attendances`, `PUT /api/attendances/{id}`, `GET /api/attendances/export`, CRUD `/api/shifts`, `/api/holidays` | | | ✔ |
| M6 | `GET /api/leaves`, `GET /api/leaves/{id}`, `PUT /api/leaves/{id}/*` | | ✔ | ✔ |
| M6 | `GET /api/leave-balances`, `PUT /api/leave-balances/{id}` | | | ✔ |
| M7 | CRUD `/api/payroll-periods`, `PUT /api/payroll-periods/{id}/*`, `GET /api/payroll-periods/{id}/payslips`, `GET /api/payroll-periods/{id}/export` | | | ✔ |
| M8 | CRUD `/api/rewards` | | | ✔ |
| M9 | CRUD `/api/announcements` (xem qua `/api/me/announcements`) | | | ✔ |
| M10 | `GET /api/reports/*` | | | ✔ |
| M11 | CRUD `/api/assets`, `POST /api/assets/{id}/assign`, `PUT /api/assets/{id}/return` | | | ✔ |
| Hệ thống | CRUD `/api/companies`, `/api/roles`, `/api/permissions`; `DELETE /api/users/{id}` | | | |

`SUPER_ADMIN` luôn có toàn quyền. Ô trống ở cột HR nghĩa là chỉ Quản trị viên.

### API "Của tôi" (chỉ cần đăng nhập)
`/api/me/profile` (xem, sửa thông tin cá nhân), `/api/me/{bank-accounts|educations|work-histories|dependents|emergency-contacts}`, `/api/me/contracts`, `/api/me/decisions` (xem, đề xuất), `/api/me/attendance` (xem tháng, `POST check-in`, `POST check-out`), `/api/me/leave-balance`, `/api/me/leaves`, `/api/me/payslips`, `/api/me/rewards`, `/api/me/assets`, `/api/me/announcements`.

## 8. Job chạy hằng ngày (1 giờ sáng)
- Hợp đồng ACTIVE quá `end_date` → EXPIRED.
- Quyết định APPROVED tới ngày hiệu lực → áp dụng vào hồ sơ, chuyển APPLIED.
- Đầu năm (1/1): tạo số ngày phép năm mới cho nhân viên đang làm.
- Dọn refresh token hết hạn (đã có).
