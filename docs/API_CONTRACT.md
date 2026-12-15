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
| PUT | `/api/auth/me` | 🔑 | `{ name, gender, dateOfBirth, phone, address, avatar, maritalStatus, idNumber, idIssueDate, idIssuePlace, taxCode, socialInsuranceNo }` | 200, User | 400 |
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
  "permissions": [ { "method": "GET", "apiPath": "/api/directory" }, { "method": "GET", "apiPath": "/api/departments" } ]
}
```

Ghi chú:
- Sai email hay sai mật khẩu đều trả cùng một thông báo 401.
- **Giới hạn đăng nhập sai:** sai 5 lần trong 15 phút với cùng một email thì khóa đăng nhập email đó 15 phút, trả **429** `{ "message": "Bạn đã nhập sai email hoặc mật khẩu 5 lần. Vui lòng thử lại sau N phút.", "retryAfterSeconds": … }` và header `Retry-After`. Áp dụng cả email không có tài khoản (không lộ email nào tồn tại); trong lúc khóa nhập đúng cũng bị từ chối; đăng nhập đúng thì xóa bộ đếm. Đổi số lần / thời gian bằng `AUTH_MAX_LOGIN_FAILURES`, `AUTH_LOCK_MINUTES`.
- Đổi mật khẩu sẽ đăng xuất mọi thiết bị khác; thiết bị hiện tại nhận Tokens mới, và `user.mustChangePassword` về `false`.
- `user.mustChangePassword: true` nghĩa là tài khoản đang dùng mật khẩu tạm do quản trị viên đặt: frontend chuyển thẳng tới trang đổi mật khẩu. **Máy chủ cũng chặn**: khi còn mật khẩu tạm chỉ gọi được `GET /api/auth/me`, `POST /api/auth/change-password`, `POST /api/auth/logout`, `POST /api/auth/refresh`; API khác trả **403** `{ "message": "Bạn đang dùng mật khẩu tạm. Hãy đổi mật khẩu trước khi dùng các chức năng khác.", "code": "MUST_CHANGE_PASSWORD" }`. Đổi xong dùng được ngay, kể cả access token đang có.
- `superAdmin: true` nghĩa là có toàn quyền, không cần xét `permissions`.
- `PUT /api/auth/me`: nhân viên chỉ tự sửa thông tin cá nhân; phòng ban, vị trí, lương, vai trò do Phòng nhân sự sửa qua `/api/users/{id}`.

## 2. Tổ chức

### 2a. Phòng ban — `/api/departments` 🛡

Phòng ban xếp thành cây (`parentId`), có trưởng phòng và thuộc một công ty.

| Trường (request) | Kiểu | Bắt buộc | Ghi chú |
|:---|:---|:---:|:---|
| code | string (≤ 20, chữ không dấu, số, `-`, `_`) | ✅ | Không trùng (không phân biệt hoa thường) |
| name | string (≤ 100) | ✅ | |
| description | string (≤ 500) | | |
| parentId | number \| null | | Phòng cha; không được là chính nó hoặc phòng con của nó |
| managerId | number \| null | | Trưởng phòng: phải là nhân viên đang làm việc **thuộc chính phòng này**. Phòng mới tạo chưa có người nên để trống, thêm nhân viên rồi sửa phòng để chọn |
| companyId | number \| null | | Đổi công ty của phòng thì mọi nhân viên trong phòng chuyển theo |

**Department (response)**: `{ id, code, name, description, parent: Ref, manager: Ref, company: Ref, employeeCount, createdAt, updatedAt }` với `Ref = { id, name }` hoặc `null`.

| Method | Đường dẫn | Thành công | Lỗi |
|:---|:---|:---|:---|
| GET | `/api/departments?keyword=` | 200, trang Department | |
| GET | `/api/departments/tree` | 200, mảng cây `{ id, code, name, manager: { id, name, avatar, position }, employeeCount, children: [...] }` | |
| GET | `/api/departments/{id}` | 200, Department | 404 |
| POST | `/api/departments` | 201, Department | 400, 404, 409 |
| PUT | `/api/departments/{id}` | 200, Department | 400, 404, 409 |
| DELETE | `/api/departments/{id}` | 204 | 400, 404 |

- `sort`: `id`, `code`, `name`, `createdAt`.
- 400 khi: phòng cha tạo vòng; trưởng phòng không thuộc phòng hoặc đã nghỉ việc; xóa phòng còn phòng con hoặc còn nhân viên.

### 2b. Vị trí công việc — `/api/positions` 🛡

| Trường (request) | Kiểu | Bắt buộc | Ghi chú |
|:---|:---|:---:|:---|
| code | string (≤ 20) | ✅ | Không trùng |
| name | string (≤ 100) | ✅ | |
| description | string (≤ 5000) | | Mô tả công việc |
| minSalary, maxSalary | number (VNĐ, ≥ 0) | | Khung lương; `minSalary ≤ maxSalary` |
| departmentId | number \| null | | Để trống: dùng chung cho mọi phòng. Có giá trị: chỉ gán cho nhân viên của phòng đó và các phòng con |

**Position (response)**: `{ id, code, name, description, minSalary, maxSalary, department: Ref, employeeCount, createdAt, updatedAt }`.

CRUD như phòng ban (`GET` danh sách có thêm `departmentId=`). `sort`: `id`, `code`, `name`, `minSalary`, `maxSalary`, `createdAt`. Xóa vị trí đang có người giữ → 400.

## 3. Nhân sự — `/api/users` 🛡

Mỗi nhân viên là một tài khoản đăng nhập kèm hồ sơ (không còn bảng `employees` riêng).

**User (response)**

```json
{
  "id": 3, "employeeCode": "NV002", "name": "Trần Thị Mai Anh", "email": "maianh.tran@saomai.vn",
  "avatar": null, "phone": "0914 274 502", "gender": "FEMALE", "dateOfBirth": "1986-07-21",
  "address": "Quận Bình Thạnh, TP. Hồ Chí Minh", "maritalStatus": "MARRIED",
  "idNumber": "077266107142", "idIssueDate": "2006-06-15", "idIssuePlace": "Cục Cảnh sát QLHC về TTXH",
  "company": { "id": 1, "name": "Công ty CP Công nghệ Sao Mai" },
  "department": { "id": 2, "name": "Phòng Hành chính – Nhân sự" },
  "position": { "id": 2, "name": "Trưởng phòng" },
  "manager": { "id": 2, "name": "Nguyễn Văn Thành" },
  "shift": { "id": 1, "name": "Hành chính" },
  "employmentType": "FULL_TIME", "startDate": "2017-03-01", "officialDate": "2017-05-01",
  "baseSalary": 32000000, "allowance": 2000000, "taxCode": "8012345002", "socialInsuranceNo": "7912345002",
  "dependentsCount": 2, "status": "ACTIVE", "resignDate": null, "resignReason": null,
  "roles": [ { "id": 2, "name": "HR" }, { "id": 3, "name": "MANAGER" } ],
  "mustChangePassword": false, "createdAt": "...", "updatedAt": "..."
}
```

- `employmentType`: `FULL_TIME`, `PROBATION`, `INTERN`, `PART_TIME`. `status`: `ACTIVE`, `ON_LEAVE`, `RESIGNED`. `maritalStatus`: `SINGLE`, `MARRIED`, `OTHER`.
- `baseSalary`, `allowance` (VNĐ) là `null` với người không có quyền xem lương (trưởng phòng chỉ có quyền xem hồ sơ).
- `shift`: ca làm việc mặc định (gửi `shiftId`); trống = dùng ca đầu tiên trong danh mục ca.
- `contractManaged: true`: nhân viên đã có hợp đồng được áp dụng; `baseSalary`, `allowance`, `position` lấy theo hợp đồng, `PUT /api/users/{id}` đổi ba giá trị này → 400 (lập hợp đồng mới thay vì sửa tay).

| Trường (request) | Tạo | Sửa | Ghi chú |
|:---|:---:|:---:|:---|
| name | ✅ | ✅ | ≤ 100 |
| email | ✅ | ✖ | Không trùng; lưu chữ thường; không sửa được |
| password | ✅ | ✖ | 8–72 ký tự, là mật khẩu tạm (`mustChangePassword: true`) |
| employeeCode | | | ≤ 20, không trùng |
| gender, dateOfBirth, phone, address, avatar, maritalStatus | | | Nhân viên phải đủ 15 tuổi |
| idNumber, idIssueDate, idIssuePlace, taxCode, socialInsuranceNo | | | Chỉ gồm chữ số (mã số thuế cho phép `-`) |
| departmentId, positionId, managerId | | | Xem quy tắc bên dưới |
| companyId | | | Bị bỏ qua khi phòng ban đã thuộc một công ty (công ty lấy theo phòng) |
| employmentType, startDate, officialDate | | | `officialDate ≥ startDate` |
| baseSalary, allowance | | | ≥ 0; lương phải nằm trong khung lương của vị trí |
| roleIds | | | Gửi danh sách (kể cả rỗng): thay toàn bộ vai trò; khi sửa mà không gửi trường này: giữ nguyên. Tạo mà để trống: nhận `USER`. Phòng nhân sự chỉ gán được `USER`, `MANAGER` |

Quy tắc toàn vẹn khi lưu (vi phạm → 400):
- Vị trí gắn với một phòng chỉ gán cho nhân viên thuộc phòng đó hoặc phòng con.
- Quản lý trực tiếp không được là chính mình hoặc người đã nghỉ việc.
- Người đang là trưởng phòng không đổi sang phòng khác được (đổi trưởng phòng trước).

| Method | Đường dẫn | Body | Thành công | Lỗi |
|:---|:---|:---|:---|:---|
| GET | `/api/users` | — | 200, trang User | |
| GET | `/api/users/{id}` | — | 200, User | 403, 404 |
| POST | `/api/users` | như bảng trên | 201, User | 400, 403, 404, 409 |
| PUT | `/api/users/{id}` | như bảng trên | 200, User | 400, 403, 404, 409 |
| PUT | `/api/users/{id}/status` | `{ status, date, reason }` | 200, User | 400, 404 |
| PUT | `/api/users/{id}/reset-password` | `{ password }` | 204 | 400, 404 |
| DELETE | `/api/users/{id}` | — | 204 | 400, 404 |

- Lọc: `keyword` (họ tên, email, mã NV, số điện thoại), `status`, `departmentId` (gồm cả phòng con), `positionId`, `employmentType`, `companyId`.
- `sort`: `id` (mặc định `id,desc`), `name`, `email`, `employeeCode`, `startDate`, `dateOfBirth`, `baseSalary`, `createdAt`.
- **Phạm vi dữ liệu**: Quản trị viên và người có quyền `POST /api/users` (Phòng nhân sự) thấy mọi người. Người khác (trưởng phòng) chỉ thấy nhân viên của các phòng mình quản lý (kể cả phòng con) và cấp dưới trực tiếp; xem hồ sơ ngoài phạm vi → 403.
- **Đổi tình trạng**: `RESIGNED` bắt buộc `date` (không trước ngày bắt đầu) và `reason`; không tự cho mình nghỉ; người đang là trưởng phòng không nghỉ việc được; nghỉ việc thì đăng xuất mọi thiết bị. `ACTIVE` / `ON_LEAVE` xóa ngày và lý do nghỉ.
- **Cấp lại mật khẩu tạm**: người nhận phải đổi ở lần đăng nhập sau; không cấp cho người đã nghỉ việc.
- 400 khi: xóa chính mình; tự gỡ vai trò `SUPER_ADMIN` của mình; xóa / gỡ quyền tài khoản `SUPER_ADMIN` cuối cùng. Gán vai trò ngoài `USER`, `MANAGER` mà không phải quản trị viên → 403.

### 3a. Mục hồ sơ

Năm loại mục `{kind}`: `bank-accounts`, `educations`, `work-histories`, `dependents`, `emergency-contacts`.

| Loại | Trường (✅ bắt buộc) |
|:---|:---|
| bank-accounts | bankName ✅, accountNumber ✅, accountHolder, branch, primary (boolean) |
| educations | school ✅, major, degree, fromYear, toYear (`fromYear ≤ toYear`) |
| work-histories | companyName ✅, position, fromDate, toDate (`fromDate ≤ toDate`), description |
| dependents | fullName ✅, relationship ✅, dateOfBirth, idNumber, taxDeduction (boolean) |
| emergency-contacts | fullName ✅, relationship, phone ✅, address |

| Method | Đường dẫn | Ai gọi |
|:---|:---|:---|
| GET, POST | `/api/users/{userId}/{kind}` | 🛡 Phòng nhân sự (xem: cả trưởng phòng, trong phạm vi) |
| PUT, DELETE | `/api/users/{userId}/{kind}/{itemId}` | 🛡 Phòng nhân sự |
| GET, POST | `/api/me/{kind}` | 🔑 Nhân viên tự quản lý mục của mình |
| PUT, DELETE | `/api/me/{kind}/{itemId}` | 🔑 Chỉ mục của mình; mục của người khác → 404 |

Response mỗi mục: `{ id, ...các trường trên }`. POST → 201, DELETE → 204.

### 3b. Hồ sơ của tôi và danh bạ

| Method | Đường dẫn | | Mô tả |
|:---|:---|:---:|:---|
| GET | `/api/me/profile` | 🔑 | Hồ sơ đầy đủ của mình (User, có lương) |
| GET | `/api/directory?keyword=&departmentId=` | 🛡 | Danh bạ người đang làm việc: `{ id, employeeCode, name, email, phone, avatar, department: Ref, position: Ref }` — **không có lương, CCCD, địa chỉ**. Mặc định 12 người một trang, `sort`: `name`, `employeeCode` |

## 3c. Hợp đồng lao động — `/api/contracts` 🛡

Nháp → (kích hoạt) **Đang hiệu lực** → **Hết hạn** (tự động khi qua ngày hết hạn) hoặc **Đã chấm dứt** (chấm dứt sớm). Hợp đồng đang hiệu lực là nguồn của lương, phụ cấp, chức danh trong hồ sơ: tới ngày hiệu lực, hệ thống chép các giá trị này vào `users`.

| Trường (request) | Kiểu | Bắt buộc | Ghi chú |
|:---|:---|:---:|:---|
| contractNo | string (≤ 30, chữ không dấu, số, `/ _ . -`) | | Không trùng (không phân biệt hoa thường). Bỏ trống: tự cấp `HD<năm hiệu lực>-<4 số>` |
| userId | number | ✅ | Nhân viên chưa nghỉ việc |
| type | `PROBATION` \| `FIXED_TERM` \| `INDEFINITE` | ✅ | Thử việc / xác định thời hạn / không xác định thời hạn |
| positionId | number \| null | | Chức danh trên hợp đồng; phải hợp với phòng ban của nhân viên (như hồ sơ). Trống: giữ chức danh hiện tại |
| startDate | `yyyy-MM-dd` | ✅ | Ngày hiệu lực |
| endDate | `yyyy-MM-dd` | | Bắt buộc và sau `startDate` với thử việc (tối đa 180 ngày) và có thời hạn (tối đa 36 tháng); phải trống với không thời hạn |
| salary, allowance | number (đồng, ≥ 0) | salary ✅ | Lương phải trong khung lương của chức danh (nếu có khung) |
| signedDate | `yyyy-MM-dd` | | Không sau hôm nay |
| note | string (≤ 500) | | |

**Contract (response)**: `{ id, contractNo, employee: { id, name, employeeCode, avatar, department: Ref, position: Ref }, type, position: Ref, startDate, endDate, salary, allowance, status, signedDate, terminatedDate, note, applied, daysLeft, createdAt, updatedAt }`. `applied`: đã chép vào hồ sơ; `daysLeft`: số ngày tới ngày hết hạn (chỉ với hợp đồng đang hiệu lực có thời hạn).

| Method | Đường dẫn | Body | Thành công | Lỗi |
|:---|:---|:---|:---|:---|
| GET | `/api/contracts?view=&type=&userId=&departmentId=&keyword=` | — | 200, trang Contract | 400, 403 |
| GET | `/api/contracts/stats` | — | 200 `{ active, probation, expiringSoon, expired, draft, withoutContract }` | 403 |
| GET | `/api/contracts/uncovered` | — | 200, trang `{ id, employeeCode, name, avatar, department, position, startDate, employmentType }` | 403 |
| GET | `/api/contracts/{id}` | — | 200, Contract | 404 |
| POST | `/api/contracts` | như bảng trên | 201, Contract (Nháp) | 400, 404, 409 |
| PUT | `/api/contracts/{id}` | như bảng trên | 200, Contract | 400 (không còn Nháp), 404, 409 |
| PUT | `/api/contracts/{id}/activate` | `{ signedDate }` (tùy chọn, mặc định hôm nay) | 200, Contract | 400, 404 |
| PUT | `/api/contracts/{id}/terminate` | `{ date, reason }` | 200, Contract | 400, 404 |
| DELETE | `/api/contracts/{id}` | — | 204 | 400 (không còn Nháp), 404 |
| GET | `/api/me/contracts` 🔑 | — | 200, mảng Contract của chính mình (không gồm Nháp) | 401 |

- `view`: `ACTIVE`, `PROBATION` (thử việc đang hiệu lực), `EXPIRING` (đang hiệu lực, hết hạn trong 30 ngày), `EXPIRED`, `TERMINATED`, `DRAFT`. `sort`: `id`, `contractNo`, `startDate` (mặc định `startDate,desc`), `endDate`, `salary`, `createdAt`.
- `withoutContract` / `uncovered`: nhân viên có mã NV, chưa nghỉ việc, không có hợp đồng đang hiệu lực tính tới hôm nay.
- **Kích hoạt** (400 khi): không còn Nháp; nhân viên đã nghỉ việc; đã qua ngày hết hạn; ngày ký sau hôm nay; chức danh không còn hợp với phòng / lương ngoài khung; **trùng thời gian với một hợp đồng đang hiệu lực khác** (mỗi người tại một thời điểm chỉ một hợp đồng hiệu lực). Ngày hiệu lực đã tới thì chép lương, phụ cấp, chức danh vào hồ sơ ngay; chưa tới thì job hằng ngày chép đúng ngày. Đồng thời: hợp đồng thử việc → loại nhân sự `PROBATION`; hợp đồng khác → `FULL_TIME` (giữ `PART_TIME`) và điền ngày chính thức nếu còn trống.
- **Chấm dứt** (400 khi): không đang hiệu lực; ngày chấm dứt sau ngày hết hạn hoặc trước ngày ký. Lý do được ghi vào `note`; lương trong hồ sơ giữ nguyên.
- **Job hằng ngày** (1 giờ sáng giờ Việt Nam và mỗi lần backend khởi động): chép hợp đồng tới ngày hiệu lực vào hồ sơ; hợp đồng đang hiệu lực đã qua ngày hết hạn → `EXPIRED`.
- **Nghỉ việc** (`PUT /api/users/{id}/status` với `RESIGNED`): hợp đồng đang hiệu lực chuyển `TERMINATED` theo ngày nghỉ việc.
- **Bản in / PDF**: giao diện dựng bản in khổ A4 từ dữ liệu hợp đồng và hồ sơ (`/admin/contracts/{id}/print`, `/contracts/{id}/print`), người dùng chọn "Lưu thành PDF" của trình duyệt; backend không sinh PDF.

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
| file | Ảnh `jpg`, `jpeg`, `png`, `gif`, `webp` (kiểm tra theo nội dung tệp, không chỉ đuôi); tối đa 1 MB. Giao diện tự thu nhỏ ảnh (cạnh dài ≤ 512 px) trước khi gửi |
| folder | `avatars` hoặc `logos` |

Thành công 201:

```json
{ "fileName": "anh.png", "folder": "avatars", "fileUrl": "/api/files/42", "size": 84213 }
```

Lưu `fileUrl` vào `avatar` (người dùng) hoặc `logo` (công ty). Ảnh lưu trong cơ sở dữ liệu (bảng `stored_files`, từ bản 2.12.0) nên không mất khi deploy lại.

`GET /api/files/{id}` 🔑: **cần đăng nhập** (ảnh hồ sơ không công khai; chưa đăng nhập → 401). Trả nội dung ảnh, `Content-Type` theo ảnh, `Cache-Control: private, max-age=86400`, `X-Content-Type-Options: nosniff`; không có → 404. Ảnh cũ dạng `/uploads/...` (trước 2.12.0) cũng cần đăng nhập, phục vụ nếu máy chủ còn giữ tệp. Giao diện không gắn đường dẫn ảnh thẳng vào thẻ `img`: `components/Avatar.jsx` tải ảnh bằng `http` (kèm token) rồi hiển thị qua blob URL; ảnh không tải được (ảnh cũ đã mất) thì hiện chữ cái đầu của tên.

Mọi trường hợp không hợp lệ (thiếu tệp, sai đuôi, nội dung không phải ảnh, quá 1 MB, sai thư mục) trả 400.

## 8. Tổng quan — `/api/dashboard` 🛡

`GET /api/dashboard` → 200:

```json
{
  "totalEmployees": 27, "totalUsers": 28, "totalCompanies": 2, "totalDepartments": 10, "totalPositions": 11,
  "totalRoles": 4, "totalPermissions": 94, "pendingLeaves": 0,
  "employeesByDepartment": [ { "id": 8, "name": "Phòng Phát triển phần mềm", "total": 5 } ]
}
```

`employeesByDepartment` xếp phòng đông nhất trước. `totalEmployees` đếm tài khoản chưa nghỉ việc; `totalUsers` đếm mọi tài khoản.

## 9. Phiên bản — `/api/version` 🔓

`GET /api/version` → `{ "version": "2.11.0" }`. Dùng để kiểm tra bản backend đang chạy sau khi deploy.

## 10. Nghỉ phép

Một đơn nghỉ (`LeaveResponse`):

```json
{
  "id": 1, "user": { "id": 2, "name": "Nguyễn Thị Lan", "email": "lan@example.com", "employeeCode": "NV014",
            "avatar": null, "department": { "id": 6, "name": "Nhóm Kinh doanh TP.HCM" } },
  "type": "SICK", "startDate": "2026-12-04", "endDate": "2026-12-07", "days": 4, "workingDays": 2.0,
  "reason": "Khám sức khỏe định kỳ", "status": "APPROVED",
  "reviewNote": "Đồng ý", "reviewedBy": { "id": 1, "name": "Quản trị viên", "email": "admin@example.com" },
  "reviewedAt": "2026-11-26T12:20:00Z", "createdAt": "2026-11-26T12:18:00Z"
}
```

- `type`: `ANNUAL` (phép năm), `SICK` (ốm), `UNPAID` (không lương). `status`: `PENDING`, `APPROVED`, `REJECTED`.
- `days`: số ngày theo lịch. `workingDays`: số ngày làm việc — không tính thứ Bảy, Chủ nhật, ngày lễ (danh mục `/api/holidays`); phép năm trừ theo số này. Tính lúc gửi đơn.
- `reviewNote`, `reviewedBy`, `reviewedAt` là `null` khi đơn còn chờ.

### 10a. Đơn của tôi — `/api/me/leaves` 🔑

Mọi tài khoản đã đăng nhập; chỉ thấy và thao tác trên đơn của chính mình.

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/me/leaves?page=&size=&sort=` | Danh sách đơn của tôi, mới nhất trước |
| GET | `/api/me/leaves/summary` | `{ "pending": 1, "approved": 2, "rejected": 0 }` |
| GET | `/api/me/leaves/preview?startDate=&endDate=` | Xem trước: `{ "workingDays": 3, "holidays": { "2027-01-01": "Tết Dương lịch" } }` |
| GET | `/api/me/leaves/team?month=2026-12` | Lịch nghỉ của phòng mình: đơn đã duyệt của đồng nghiệp cùng phòng `[{ id, user: {id, name}, avatar, type, startDate, endDate, workingDays }]` (không có lý do) |
| GET | `/api/me/leave-balance?year=2026` | Quỹ phép năm của tôi (bên dưới); chưa có thì tạo theo chính sách |
| POST | `/api/me/leaves` | Gửi đơn: `{ type, startDate, endDate, reason }` → 201 |
| DELETE | `/api/me/leaves/{id}` | Rút đơn còn chờ duyệt → 204 |

Lỗi: ngày kết thúc trước ngày bắt đầu, ngày bắt đầu đã qua, quá 30 ngày, khoảng ngày chỉ có thứ Bảy / Chủ nhật / ngày lễ, đơn phép năm vượt số ngày còn có thể xin, thực tập sinh xin phép năm, rút đơn đã xử lý → 400; trùng khoảng ngày với đơn chờ / đã duyệt → 409; đơn của người khác → 404.

**Quỹ phép năm (`Balance`)** — chỉ quản lý phép năm; nghỉ ốm, không lương không trừ quỹ:

```json
{ "id": 7, "user": { ... }, "year": 2026, "eligible": true, "entitledDays": 13.0, "usedDays": 5.0,
  "pendingDays": 2.0, "remainingDays": 8.0, "availableDays": 6.0, "defaultDays": 13.0 }
```

- `entitledDays` mặc định = `defaultDays` = 12 + 1 ngày cho mỗi đủ 5 năm thâm niên (tính tới 1/1); người vào làm trong năm tính theo số tháng còn lại (kể cả tháng vào làm), làm tròn tới 0,5. Thực tập sinh: `eligible: false`, các số bằng 0.
- `usedDays` tự tính lại từ đơn phép năm đã duyệt (đơn vắt qua năm mới trừ phần của từng năm). `availableDays` = `remainingDays` − `pendingDays` (đơn chờ duyệt giữ chỗ).

### 10b. Duyệt đơn — `/api/leaves` 🛡

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/leaves?status=&type=&departmentId=&from=&to=&keyword=&page=&size=&sort=` | Đơn trong phạm vi; lọc theo trạng thái, loại, phòng ban (gồm phòng con), khoảng ngày; tìm theo tên / email / mã nhân viên người gửi |
| GET | `/api/leaves/calendar?month=2026-12&departmentId=` | Lịch nghỉ: mảng đơn chờ duyệt và đã duyệt có ngày trong tháng (quyền như xem chi tiết) |
| GET | `/api/leaves/{id}` | Chi tiết |
| PUT | `/api/leaves/{id}/approve` | Duyệt, body tùy chọn `{ "note": "..." }`; đơn phép năm trừ vào quỹ phép |
| PUT | `/api/leaves/{id}/reject` | Từ chối, **bắt buộc** `{ "note": "lý do" }` |

- **Phạm vi:** Phòng nhân sự (có quyền `POST /api/users`) và `SUPER_ADMIN` thấy mọi đơn. Trưởng phòng chỉ thấy, duyệt đơn của nhân viên các phòng mình quản lý (kể cả phòng con) và người nhận mình là quản lý trực tiếp; không thấy đơn của chính mình. Đơn ngoài phạm vi → 403.
- Duyệt đơn đã xử lý, tự duyệt đơn của chính mình, từ chối không có lý do, duyệt đơn phép năm khi quỹ không còn đủ → 400.
- Nhân viên nghỉ việc: đơn còn chờ tự chuyển `REJECTED`, ghi chú "Tự động từ chối do nhân viên nghỉ việc".

### 10c. Quỹ phép năm — `/api/leave-balances` 🛡

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/leave-balances?year=&departmentId=&keyword=&page=&size=` | Quỹ phép của mọi nhân viên trong năm (mặc định năm nay; xem năm nay thì tự tạo quỹ còn thiếu). Sắp xếp: `id`, `entitledDays`, `usedDays` |
| PUT | `/api/leave-balances/{id}` | Sửa số ngày được cấp `{ "entitledDays": 14.5 }` (0–60, bội số 0,5) |

Lỗi: số ngày không phải bội số 0,5, nhỏ hơn số đã dùng + đang chờ, tự sửa quỹ phép của chính mình → 400.

## 11. Chấm công

Tuần làm việc thứ Hai – thứ Sáu; thứ Bảy, Chủ nhật, ngày lễ không chấm công. Giờ vào / ra trả về theo giờ Việt Nam, dạng `"08:12:00"`.

- **Trễ** = giờ vào − (giờ bắt đầu ca + số phút cho phép trễ), không âm. **Sớm** = giờ kết thúc ca − giờ ra, không âm.
- **Công của ngày:** 0 nếu thiếu giờ vào hoặc giờ ra, hoặc không có mặt trong giờ ca; 0,5 nếu trễ + sớm từ một nửa thời gian làm việc của ca trở lên (ca 8 tiếng: từ 4 tiếng); còn lại 1.
- **Công tính lương** = công chấm + số ngày nghỉ phép năm đã duyệt. **Vắng** = ngày làm việc đã qua, trong thời gian làm việc, không chấm và không có đơn nghỉ (người đang tạm nghỉ không tính).

`DayRecord`: `{ "id", "date", "shiftCode": "HC", "checkIn": "08:12:00", "checkOut": "17:15:00", "lateMinutes": 7, "earlyMinutes": 0, "workValue": 1.00, "note": null }`.

`Row` (một nhân viên trong tháng): `{ "employee": { id, employeeCode, name, avatar, department, position }, "status", "shift", "startDate", "resignDate", "records": [DayRecord], "leaves": { "2026-11-24": "ANNUAL" }, "totals": { workDays, annualLeaveDays, sickLeaveDays, unpaidLeaveDays, payableDays, lateCount, lateMinutes, earlyCount, earlyMinutes, missingCheckOut, absentDays } }`.

### 11a. Chấm công của tôi — `/api/me/attendance` 🔑

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/me/attendance?month=2026-12` | `{ month, standardDays, holidays, today: { date, workingDay, offReason, shift, record, canCheckIn, canCheckOut }, row: Row }` |
| POST | `/api/me/attendance/check-in` | Vào ca → 200 DayRecord |
| POST | `/api/me/attendance/check-out` | Ra ca → 200 DayRecord; bấm lại lấy giờ ra mới nhất |

Lỗi vào ca: cuối tuần, ngày lễ, đang tạm nghỉ, có đơn nghỉ đã duyệt hôm nay, đã hết giờ ca, chưa có ca nào → 400; đã vào ca hôm nay → 409. Ra ca khi chưa vào ca → 400.

### 11b. Bảng công — `/api/attendances` 🛡

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/attendances?month=&departmentId=&keyword=&page=&size=` | `{ month, standardDays, today, holidays, meta, result: [Row] }`; Phòng nhân sự xem toàn bộ, Trưởng phòng xem phòng mình. Gồm nhân viên đang làm hoặc nghỉ việc trong tháng, có mã nhân viên hoặc phòng ban |
| GET | `/api/attendances/export?month=&departmentId=&keyword=` | Tệp Excel `bang-cong-<tháng>.xlsx`: mỗi dòng một nhân viên, mỗi cột một ngày (1 / 0,5 / P / Ô / KL / L / V) và các cột tổng |
| POST | `/api/attendances` | Thêm công cho ngày chưa chấm: `{ userId, workDate, checkIn: "08:20", checkOut: "17:00", note }` → 201 |
| PUT | `/api/attendances/{id}` | Sửa công: `{ checkIn, checkOut, note }` → 200 (để trống cả hai giờ = không tính công) |

Lỗi thêm / sửa: thiếu lý do (`note`), ngày chưa tới, cuối tuần / ngày lễ, ngoài thời gian làm việc của nhân viên, ngày có đơn nghỉ đã duyệt, có giờ ra mà không có giờ vào, giờ ra không sau giờ vào, tự sửa công của chính mình → 400; ngày đã có dòng chấm công (khi thêm) → 409.

## 12. Ca làm việc, ngày lễ 🛡

**Ca (`/api/shifts`)** — `code` (không trùng, lưu chữ hoa), `name`, `startTime`, `endTime` (sau giờ bắt đầu, không qua nửa đêm), `breakMinutes` (0–240, ngắn hơn ca), `lateGraceMinutes` (0–120). Response thêm `workMinutes` (thời gian làm đã trừ nghỉ). CRUD như mục quy ước; xóa ca đang gán cho nhân viên hoặc đã có chấm công → 400. Hệ thống chưa có ca nào thì tự tạo ca `HC` Hành chính 08:00 – 17:00, nghỉ 60 phút, cho phép trễ 5 phút.

**Ngày lễ (`/api/holidays`)** — `holidayDate` (không trùng), `name`; response thêm `weekend` (ngày lễ rơi vào cuối tuần). `GET /api/holidays?year=2026` lọc theo năm (mặc định năm nay). Ngày nghỉ bù thêm như một ngày lễ. Đơn đã gửi giữ số ngày làm việc tính lúc gửi.

---

## 13. Quyết định nhân sự

Một quyết định (`Decision`):

```json
{
  "id": 4, "decisionNo": "QD2026-0003",
  "employee": { "id": 24, "employeeCode": "NV023", "name": "Hồ Văn Lộc", "avatar": null,
                "department": { "id": 9, "name": "Phòng Kiểm thử chất lượng" }, "position": { "id": 9, "name": "Kỹ sư kiểm thử" } },
  "type": "APPOINTMENT",
  "oldDepartment": { "id": 9, "name": "Phòng Kiểm thử chất lượng" }, "newDepartment": null,
  "oldPosition": { "id": 9, "name": "Kỹ sư kiểm thử" }, "newPosition": { "id": 3, "name": "Trưởng nhóm" },
  "oldSalary": 17000000, "newSalary": 21000000, "salaryVisible": true,
  "effectiveDate": "2027-01-01", "reason": "Bổ nhiệm trưởng nhóm kiểm thử tự động",
  "status": "APPROVED", "proposedBy": { "id": 23, "name": "Cao Thị Bích Ngọc" },
  "reviewedBy": { "id": 3, "name": "Trần Thị Mai Anh" }, "reviewedAt": "...", "reviewNote": "Đồng ý",
  "appliedAt": null, "createdAt": "..."
}
```

- `type`: `APPOINTMENT` (bổ nhiệm), `SALARY_INCREASE` (tăng lương), `TRANSFER` (điều chuyển), `DEMOTION` (giáng chức). `status`: `PENDING` → `APPROVED` → `APPLIED`; `PENDING` → `REJECTED`.
- `old*` chụp phòng ban, vị trí, lương lúc lập đề xuất (chụp lại lúc duyệt); `new*` trống = giữ nguyên. `decisionNo` cấp khi duyệt, dạng `QD<năm>-<số>`.
- Áp dụng = chép phòng ban (kèm công ty của phòng), vị trí, lương mới vào hồ sơ; quản lý trực tiếp đang là trưởng phòng cũ thì chuyển sang trưởng phòng mới. Duyệt mà ngày hiệu lực ≤ hôm nay thì áp dụng ngay; còn lại job 1 giờ 10 sáng (và lúc khởi động) áp dụng khi tới ngày.
- Lương: Phòng nhân sự và chính chủ thấy `oldSalary`, `newSalary`; Trưởng phòng không thấy `oldSalary` (`salaryVisible: false`), chỉ thấy `newSalary` của đề xuất do mình lập.

### 13a. Danh sách, đề xuất, duyệt — `/api/decisions` 🛡

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/decisions?status=&type=&departmentId=&userId=&keyword=&page=&size=&sort=` | Quyết định trong phạm vi (Trưởng phòng: phòng mình, không gồm của chính mình); tìm theo tên, mã NV, số quyết định. Sắp xếp: `id`, `effectiveDate`, `createdAt`, `decisionNo`, `status`, `type` |
| GET | `/api/decisions/stats` | `{ "pending", "approved", "applied", "rejected" }` trong phạm vi (quyền như xem chi tiết) |
| GET | `/api/decisions/{id}` | Chi tiết |
| POST | `/api/decisions` | Đề xuất `{ userId, type, newDepartmentId, newPositionId, newSalary, effectiveDate, reason }` → 201 |
| PUT | `/api/decisions/{id}/approve` | Duyệt, body tùy chọn `{ "note" }` |
| PUT | `/api/decisions/{id}/reject` | Từ chối, **bắt buộc** `{ "note" }` |
| GET | `/api/users/{id}/salary-history` | Lương theo thời gian `[{ date, salary, source: "CONTRACT" / "DECISION", label }]`; chỉ Phòng nhân sự xem được lương người khác (quyền `GET /api/users/{id}/*`) |

Quy tắc (400 nếu sai): bổ nhiệm phải đổi vị trí; tăng lương chỉ đổi lương, lương mới cao hơn hiện tại; điều chuyển phải đổi phòng ban; giáng chức có lương mới thấp hơn hiện tại; vị trí sau quyết định dùng chung hoặc thuộc phòng sau quyết định (kể cả phòng cha); lương sau quyết định trong khung của vị trí; người đang là trưởng phòng không điều chuyển được (đổi trưởng phòng trước); ngày hiệu lực không trước ngày vào làm, không trước quyết định đã áp dụng gần nhất, tối đa một năm tới; không lập cho người đã nghỉ việc; không tự duyệt / từ chối quyết định về chính mình; từ chối phải có lý do. Đã có đề xuất cùng loại đang chờ → 409. Đề xuất cho người ngoài phạm vi → 403. Nghỉ việc: đề xuất chờ và quyết định chưa tới ngày tự chuyển `REJECTED` ("Tự động hủy do nhân viên nghỉ việc").

### 13b. Của tôi — `/api/me/decisions` 🔑

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/me/decisions` | Mọi quyết định về tôi, mới nhất trước |
| POST | `/api/me/decisions` | Tự đề xuất cho mình (như trên, không có `userId`) → 201 |
| DELETE | `/api/me/decisions/{id}` | Rút đề xuất **do mình lập** còn chờ duyệt → 204 (không phải người lập → 404, đã xử lý → 400) |
| GET | `/api/me/salary-history` | Lịch sử lương của tôi |

## 14. Lương

Kỳ lương (`Period`): `{ id, year, month, standardDays, status: "DRAFT" | "LOCKED", lockedBy, lockedAt, calculatedAt, headcount, totalIncome, totalInsurance, totalTax, totalNet, settings: { personalDeduction, dependentDeduction, insuranceRate, employerInsuranceRate, insuranceSalaryCap, taxBrackets, flatTaxRate, flatTaxThreshold }, createdAt }`. `settings` là thông số đã dùng khi tính (chép từ cấu hình lúc tạo / tính lại; kỳ đã chốt giữ nguyên).

Phiếu lương (`Payslip`): `{ id, periodId, year, month, periodStatus, employee: { id, employeeCode, name, avatar, department, position }, baseSalary, allowance, standardDays, actualDays, earnedSalary, insuranceAllowance, grossSalary, bonus, penalty, insurance, dependentsCount, familyDeduction, taxMethod: "PROGRESSIVE" | "FLAT", taxableIncome, personalIncomeTax, netSalary }` (tiền: đồng).

Cách tính:

- **Công:** công chuẩn = số ngày làm việc trong tháng (thứ Hai – thứ Sáu, đã trừ ngày lễ); công thực = công chấm + ngày nghỉ phép năm đã duyệt, không vượt công chuẩn. Ngày lễ đã nằm sẵn trong lương tháng nên không cộng vào công thực (Điều 112 Bộ luật Lao động 2019: nghỉ lễ hưởng nguyên lương; cách quy đổi do quy chế lương của doanh nghiệp).
- **Lương theo công** = lương × công thực ÷ công chuẩn. **Tổng thu nhập** = lương theo công + phụ cấp (+ khoản bù bảo hiểm); thu nhập trong kỳ = tổng + thưởng (khen thưởng có tiền của tháng, M8).
- **Bảo hiểm người lao động** = 10,5% (BHXH 8%, BHYT 1,5%, BHTN 1%) × min(lương, mức trần 46.800.000đ = 20 lần lương cơ sở). Chỉ người có hợp đồng lao động (toàn thời gian, bán thời gian); tháng có từ 14 ngày làm việc không hưởng lương trở lên (vào làm / nghỉ việc giữa tháng, nghỉ không lương, vắng) thì không đóng.
- **Thử việc (hợp đồng thử việc riêng), thực tập:** không thuộc diện đóng bảo hiểm bắt buộc; được trả thêm khoản bằng phần bảo hiểm công ty phải đóng (21,5%) tính trên lương theo công (Điều 168 Bộ luật Lao động 2019).
- **Thuế TNCN** (hợp đồng lao động): thu nhập tính thuế = thu nhập − bảo hiểm − 15.500.000 − 6.200.000 × số người phụ thuộc đăng ký giảm trừ (không âm), áp biểu lũy tiến từng phần 5 bậc theo tháng: đến 10 triệu 5%; trên 10 đến 30 triệu 10%; trên 30 đến 60 triệu 20%; trên 60 đến 100 triệu 30%; trên 100 triệu 35%. Thử việc / thực tập: khấu trừ 10% trên thu nhập khi từ 5.000.000đ trở lên.
- **Khấu trừ bồi thường thiệt hại** (vi phạm có tiền, M8): luật cấm phạt tiền thay kỷ luật (Điều 127 Bộ luật Lao động 2019); chỉ khấu trừ bồi thường, trừ sau thuế (không giảm thu nhập tính thuế), mỗi tháng tối đa 30% tiền lương thực trả sau bảo hiểm và thuế (Điều 102, 129).
- **Thực lĩnh** = thu nhập − bảo hiểm − thuế − khấu trừ. Người nghỉ việc giữa tháng vẫn có phiếu lương theo công đã làm.
- **Nguồn:** Nghị quyết 110/2025/UBTVQH15 (giảm trừ gia cảnh, áp dụng từ kỳ tính thuế 2026); Luật Thuế thu nhập cá nhân số 109/2025/QH15 (Điều 9 biểu thuế 5 bậc, Điều 10 giảm trừ; thu nhập từ tiền lương áp dụng từ kỳ tính thuế 2026); Luật Bảo hiểm xã hội 2024, Nghị định 158/2025/NĐ-CP (đối tượng đóng, quy tắc 14 ngày); Bộ luật Lao động 2019 (Điều 48, 112, 168). Tổng hợp từ bài viết của thuvienphapluat.vn, Báo Chính phủ, Tuổi Trẻ, KPMG — **cần đối chiếu văn bản gốc** trước khi dùng thật, nhất là mức trần lương đóng bảo hiểm và ngưỡng khấu trừ 10%.
- Mọi thông số trên nằm trong `application.yml` (`app.payroll.*`, đổi bằng biến môi trường `PAYROLL_*`), không viết cứng trong code; mỗi kỳ lương lưu lại thông số đã dùng.

### 14a. Kỳ lương — `/api/payroll-periods` 🛡 (Phòng nhân sự)

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/payroll-periods?year=` | Kỳ lương (mới nhất trước) kèm tổng |
| GET | `/api/payroll-periods/{id}` | Chi tiết |
| POST | `/api/payroll-periods` | `{ year, month }` → 201: tạo kỳ và tính phiếu cho mọi người có lương làm việc trong tháng (có mã NV hoặc phòng ban, vào làm trước cuối tháng, chưa nghỉ việc hoặc nghỉ trong / sau tháng đó) |
| PUT | `/api/payroll-periods/{id}/recalculate` | Tính lại toàn bộ (bảng công, hồ sơ, thông số hiện hành) khi còn nháp |
| PUT | `/api/payroll-periods/{id}/lock` | Chốt (chỉ sau ngày cuối tháng, phải có phiếu) |
| DELETE | `/api/payroll-periods/{id}` | Xóa kỳ nháp → 204 |
| GET | `/api/payroll-periods/{id}/payslips?keyword=&departmentId=&page=&size=` | Phiếu lương của kỳ (theo mã NV) |
| GET | `/api/payroll-periods/{id}/export` | Tệp Excel `bang-luong-<năm>-<tháng>.xlsx` (có dòng tổng) |

Lỗi: tháng chưa tới, tháng / năm sai → 400; trùng kỳ → 409; tính lại / chốt / xóa kỳ đã chốt, chốt khi tháng chưa kết thúc hoặc chưa có phiếu → 400.

### 14b. Phiếu lương của tôi — `/api/me/payslips` 🔑

`GET /api/me/payslips` → phiếu lương của tôi ở các kỳ **đã chốt**, mới nhất trước.

## 15. Khen thưởng & vi phạm

`Reward`: `{ id, employee: { id, employeeCode, name, avatar, department }, kind: "REWARD" | "DISCIPLINE", title, decisionDate, amount, payrollMonth: "YYYY-MM" | null, description, createdBy, locked, createdAt }`. `amount`: tiền thưởng, hoặc (vi phạm) khoản bồi thường thiệt hại khấu trừ vào lương; 0 nếu không có tiền. `locked: true` khi kỳ lương của `payrollMonth` đã chốt.

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/rewards?kind=&payrollMonth=&keyword=&departmentId=&userId=&page=&size=&sort=` 🛡 | Danh sách (HR). Sắp xếp: `id`, `decisionDate`, `amount`, `payrollMonth`, `createdAt` |
| GET | `/api/rewards/summary?...` 🛡 | `{ rewardCount, rewardAmount, disciplineCount, disciplineAmount }` theo cùng bộ lọc (quyền như xem chi tiết) |
| GET | `/api/rewards/{id}` 🛡 | Chi tiết |
| POST | `/api/rewards` 🛡 | `{ userId, kind, title, decisionDate, amount, payrollMonth, description }` → 201 |
| PUT | `/api/rewards/{id}` 🛡 | Sửa (như POST) |
| DELETE | `/api/rewards/{id}` 🛡 | 204 |
| GET | `/api/me/rewards` 🔑 | Khen thưởng / vi phạm của tôi |

Lỗi (400): số tiền âm; có tiền mà không chọn tháng lương; tháng lương trước tháng của ngày quyết định; ngày quyết định sau hôm nay; ghi mới cho người đã nghỉ việc; thêm / sửa / xóa khoản thuộc tháng lương đã chốt. Khoản có tiền vào kỳ lương của tháng đó: kỳ còn nháp thì **Tính lại** để cập nhật; kỳ đã chốt không đổi.

## 16. Báo cáo

Chỉ đọc, quyền `GET /api/reports/**` 🛡 (Phòng nhân sự). Chỉ tính nhân viên (có mã nhân viên hoặc phòng ban), không tính tài khoản hệ thống.

| Phương thức | Đường dẫn | Trả về |
|:---|:---|:---|
| GET | `/api/reports/payroll-cost?year=&groupBy=department\|company\|employmentType` | `{ year, groupBy, groups[], months: [{ month, status, headcount, income, employeeInsurance, employerInsurance, tax, net, cost, byGroup: { nhóm: số tiền } }], totalCost }` — mỗi kỳ lương của năm một dòng; `cost` = tổng thu nhập + bảo hiểm phần công ty đóng; nhóm theo hồ sơ hiện tại của người nhận |
| GET | `/api/reports/headcount` | `{ date, total, byDepartment, byCompany, byEmploymentType, byGender, byAge }` (mỗi mục `[{ label, count }]`) — người chưa nghỉ việc; độ tuổi: dưới 25, 25–34, 35–44, 45–54, từ 55 |
| GET | `/api/reports/turnover?year=` | `{ year, months: [{ month, hires, leaves, headcountEnd }], totalHires, totalLeaves, rate }` — vào mới theo ngày vào làm, nghỉ theo ngày nghỉ việc; `rate` = số nghỉ ÷ nhân sự bình quân cuối các tháng (%) |
| GET | `/api/reports/contracts-expiring?days=60` | `[{ contractId, contractNo, employeeId, employeeCode, name, department, type, endDate, daysLeft, hasDraftRenewal }]` — hợp đồng đang hiệu lực hết hạn trong `days` ngày tới (1–365), gần hết trước |
| GET | `/api/reports/lateness?month=YYYY-MM` | `{ month, workDays, lateCount, rate, byDepartment: [{ department, workDays, lateCount, lateMinutes, rate }], top: [{ employeeId, employeeCode, name, department, lateCount, lateMinutes }] }` — `rate` = số lần trễ ÷ ngày có chấm công (%); `top` tối đa 10 người |
| GET | `/api/reports/{name}/export?…` | Tệp `.xlsx` của báo cáo `name` (`payroll-cost`, `headcount`, `turnover`, `contracts-expiring`, `lateness`), nhận cùng tham số |

Lỗi (400): `groupBy` không hợp lệ, `days` ngoài 1–365, tên báo cáo không có.

## 17. Nội quy, chính sách, thông báo

`Announcement`: `{ id, title, content, category: "REGULATION" | "POLICY" | "NOTICE", pinned, publishedAt, effectiveDate, status: "DRAFT" | "SCHEDULED" | "PUBLISHED", createdBy, createdAt, updatedAt, readCount, audience, read }`. `publishedAt` (giờ Việt Nam, không múi giờ): trống = nháp, tương lai = hẹn giờ. `readCount` / `audience` (số đã xác nhận đọc / số nhân viên đang làm việc) chỉ có ở API của Phòng nhân sự; `read` chỉ có ở `/api/me`.

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/announcements?category=&status=&keyword=&page=&size=&sort=` 🛡 | Danh sách (HR). Sắp xếp: `id`, `publishedAt`, `createdAt`, `updatedAt`, `title` |
| GET | `/api/announcements/{id}` 🛡 | Chi tiết |
| GET | `/api/announcements/{id}/reads` 🛡 | `{ read: [{ id, employeeCode, name, avatar, department, readAt }], unread: [...] }` — chưa đọc tính trong nhân viên đang làm việc |
| POST | `/api/announcements` 🛡 | `{ title, content, category, pinned, publishedAt, effectiveDate }` → 201 |
| PUT | `/api/announcements/{id}` 🛡 | Sửa (như POST); sửa tiêu đề / nội dung của nội quy, chính sách đã công bố thì xóa các xác nhận đã đọc |
| DELETE | `/api/announcements/{id}` 🛡 | 204 (xóa luôn lượt đọc) |
| GET | `/api/me/announcements?category=` 🔑 | Bài đã công bố, ghim lên đầu rồi mới nhất trước, kèm `read` |
| GET | `/api/me/announcements/{id}` 🔑 | Một bài đã công bố (nháp / hẹn giờ → 404) |
| POST | `/api/me/announcements/{id}/read` 🔑 | Xác nhận đã đọc → 204; gọi lại không đổi |

Lỗi (400): thiếu tiêu đề / nội dung / loại, tiêu đề quá 200 hoặc nội dung quá 20.000 ký tự, nội quy / chính sách không có ngày hiệu lực.

## 18. Tài sản cấp phát

`Asset`: `{ id, code, name, category, serialNo, purchaseDate, value, status: "AVAILABLE" | "ASSIGNED" | "BROKEN" | "LOST", note, holder: { id, employeeCode, name, avatar, department } | null, assignedDate, createdAt }`. `value`: nguyên giá (đồng). `Assignment`: `{ id, asset: { id, code, name, category, serialNo, value }, employee, assignedDate, returnedDate, returnCondition: "GOOD" | "BROKEN" | "LOST" | null, note, assignedBy }`.

| Phương thức | Đường dẫn | Mô tả |
|:---|:---|:---|
| GET | `/api/assets?status=&category=&keyword=&userId=&page=&size=&sort=` 🛡 | Danh sách (HR). `keyword` tìm cả tên / mã người đang giữ; `userId`: tài sản người đó đang giữ. Sắp xếp: `id`, `code`, `name`, `category`, `purchaseDate`, `value`, `status`, `createdAt` |
| GET | `/api/assets/summary` 🛡 | `{ total, byStatus, totalValue, assignedValue, categories }` (quyền như xem chi tiết) |
| GET | `/api/assets/assignments?userId=` 🛡 | Các lần một nhân viên được cấp, đang giữ lên trước (tab hồ sơ; quyền như xem chi tiết) |
| GET | `/api/assets/{id}` 🛡 | Chi tiết, kèm người đang giữ |
| GET | `/api/assets/{id}/history` 🛡 | Lịch sử cấp phát, mới nhất trước |
| POST | `/api/assets` 🛡 | `{ code, name, category, serialNo, purchaseDate, value, status, note }` → 201; mã viết hoa, không trùng |
| PUT | `/api/assets/{id}` 🛡 | Sửa (như POST). `status` chỉ đổi giữa `AVAILABLE`, `BROKEN`, `LOST` khi không đang cấp |
| DELETE | `/api/assets/{id}` 🛡 | 204; tài sản đang cấp hoặc đã có lịch sử cấp phát → 400 |
| POST | `/api/assets/{id}/assign` 🛡 | `{ userId, assignedDate, note }` → 201 Assignment; tài sản chuyển `ASSIGNED` |
| PUT | `/api/assets/{id}/return` 🛡 | `{ returnedDate, condition, note }` → Assignment; tài sản về `AVAILABLE` / `BROKEN` / `LOST` theo `condition` |
| GET | `/api/me/assets` 🔑 | Tài sản tôi đã / đang giữ |

Lỗi (400): trùng mã; nguyên giá âm; ngày mua sau hôm nay; đặt `ASSIGNED` bằng tay hoặc đổi tình trạng khi đang cấp; cấp tài sản không ở trong kho, cho người đã nghỉ việc, ngày cấp sau hôm nay / trước ngày mua / trước ngày vào làm / trước lần thu hồi gần nhất; thu hồi tài sản không đang cấp, ngày thu hồi trước ngày cấp hoặc sau hôm nay. Cho nghỉ việc hoặc xóa tài khoản người còn giữ tài sản → 400.

## Phân quyền

Mô hình: **Người dùng ↔ Vai trò ↔ Quyền**, trong đó mỗi quyền là một cặp (`method`, `apiPath`).

Với các API đánh dấu 🛡, backend lấy vai trò của người gọi từ cơ sở dữ liệu ở **mỗi request** và cho qua khi có một quyền khớp phương thức và đường dẫn. Vì vậy quản trị viên đổi quyền là có hiệu lực ngay, người dùng không cần đăng nhập lại.

Dữ liệu khởi tạo (tạo tự động lần chạy đầu, sau đó quản trị viên chỉnh tùy ý trên giao diện):

| Vai trò | Quyền |
|:---|:---|
| `SUPER_ADMIN` | Toàn quyền (kể cả API mới chưa khai báo quyền) |
| `HR` | Phòng nhân sự: thêm / sửa hồ sơ, đổi tình trạng, cấp lại mật khẩu tạm, mục hồ sơ; hợp đồng lao động; quản lý phòng ban, vị trí; xem công ty, vai trò, tổng quan; xem và duyệt mọi đơn nghỉ, quỹ phép năm; ca làm việc, ngày lễ, bảng công (sửa công, xuất Excel); đề xuất, duyệt quyết định nhân sự; kỳ lương (tạo, tính lại, chốt, xuất Excel); khen thưởng / vi phạm; nội quy, chính sách, thông báo; tài sản (cấp, thu hồi); xem và xuất báo cáo. Gán được vai trò `USER`, `MANAGER` |
| `MANAGER` | Trưởng phòng: xem danh sách và hồ sơ nhân sự **trong phạm vi phòng mình** (không thấy lương), xem và duyệt đơn nghỉ, xem bảng công, xem và đề xuất quyết định nhân sự cho phòng mình; xem phòng ban, vị trí, danh bạ |
| `USER` | Nhân viên: danh bạ (`GET /api/directory`), xem phòng ban và vị trí (sơ đồ tổ chức). Hồ sơ, mục hồ sơ, đơn nghỉ, quỹ phép, chấm công của mình dùng `/api/me/**`, `/api/auth/**` nên không cần quyền. Tài khoản tạo mà không chọn vai trò nhận vai trò này |

Danh mục quyền nằm ở `seed/PermissionCatalog.java`: 12 quyền nhân sự và danh bạ, 5 quyền cho mỗi nhóm `DEPARTMENT`, `POSITION`, `COMPANY`, `ROLE`, `PERMISSION`, 6 quyền `CONTRACT` (5 quyền xem / thêm / sửa / xóa và `PUT /api/contracts/{id}/*` kích hoạt, chấm dứt), 1 quyền `DASHBOARD`, 5 quyền `LEAVE` (xem danh sách, xem chi tiết / lịch nghỉ, duyệt / từ chối, xem và sửa quỹ phép), 4 quyền `ATTENDANCE` (xem bảng công, xuất Excel, thêm công, sửa công), 5 quyền cho mỗi nhóm `SHIFT`, `HOLIDAY`, 4 quyền `DECISION` (xem danh sách, xem chi tiết / số liệu, đề xuất, duyệt / từ chối), 7 quyền `PAYROLL` (xem danh sách, chi tiết, tạo, xóa, tính lại / chốt, xem phiếu, xuất Excel), 5 quyền `REWARD`, 6 quyền `ANNOUNCEMENT` (5 quyền xem / thêm / sửa / xóa và xem ai đã đọc), 8 quyền `ASSET` (5 quyền xem / thêm / sửa / xóa, lịch sử, cấp, thu hồi), 1 quyền `REPORT` (`GET /api/reports/**`) — tổng 94. Quyền mới thêm vào danh mục được tạo khi khởi động và cấp cho vai trò mặc định đã có, không đụng tới quyền quản trị viên đã chỉnh tay.

Giao diện: người có ít nhất một quyền quản lý (thêm phòng ban / công ty, xem nhân sự, đơn nghỉ, vai trò, quyền) được vào giao diện quản trị `/admin`; còn lại chỉ dùng giao diện nhân viên `/`.
