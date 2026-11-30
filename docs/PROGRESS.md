# Tiến độ

> Cập nhật lần cuối: 2026-11-30 — bản 2.2.0

## Đã xong

### Bản 1.x (MVP)
- [x] CRUD một bảng `employees` (Spring Boot + React), CI/CD lên Render + Vercel

### Bản 2.0.0 — hoàn thiện sản phẩm
Backend
- [x] Đăng nhập bằng JWT (access token 15 phút) + refresh token dùng một lần (7 ngày), đăng ký, đăng xuất
- [x] Hồ sơ cá nhân, đổi mật khẩu
- [x] Người dùng, Công ty, Vai trò, Quyền: CRUD + phân trang + tìm kiếm + sắp xếp
- [x] Nhân viên: thêm phân trang, tìm kiếm, sắp xếp
- [x] Phân quyền động theo vai trò (đường dẫn + phương thức), có hiệu lực ngay khi đổi
- [x] Tải ảnh đại diện / logo
- [x] Tổng quan: số liệu tổng và nhân viên theo phòng ban
- [x] Dữ liệu khởi tạo: 26 quyền, 3 vai trò, tài khoản quản trị đầu tiên
- [x] Xử lý lỗi thống nhất, Swagger UI
- [x] 29 test tự động (chạy bằng H2, không cần MySQL)

Frontend
- [x] Routing, bảo vệ trang theo đăng nhập và theo quyền, trang 403 / 404, error boundary
- [x] Component dùng chung (Layout, Button, Fields, DataTable, CrudPage, Modal, Toast…)
- [x] Trang: Đăng nhập, Đăng ký, Tổng quan, Hồ sơ, Nhân viên, Công ty, Người dùng, Vai trò, Quyền
- [x] Tự đổi access token khi hết hạn; responsive điện thoại / máy tính

### Bản 2.1.0 — hai giao diện user / admin, nghỉ phép
Mục tiêu: thiết kế cơ sở dữ liệu, 2 giao diện cho nhân viên và quản trị, chức năng cơ bản cho mỗi bên, deploy.
- [x] Bảng `leave_requests` (đơn nghỉ phép), 3 quyền `LEAVE`, vai trò HR được duyệt nghỉ
- [x] Giao diện nhân viên `/` (menu ngang): trang chủ, nghỉ phép của tôi (gửi / rút đơn), danh bạ chỉ xem, hồ sơ
- [x] Giao diện quản trị `/admin` (menu dọc): tổng quan (thêm số đơn chờ duyệt), duyệt / từ chối nghỉ phép, các trang quản lý cũ
- [x] Đăng nhập xong tự vào đúng giao diện theo quyền; nhân viên vào `/admin` bị chặn 403
- [x] 34 test tự động (thêm 5 test nghỉ phép)

### Bản 2.1.1 — quản lý cấu trúc bảng bằng Flyway
- [x] Thêm Flyway: `V1__init.sql` tạo đúng 9 bảng của bản 2.1.0 (sinh từ entity, chạy được trên MySQL 8 và TiDB)
- [x] Hibernate chuyển từ `ddl-auto: update` sang `validate`: không còn tự sửa bảng, entity lệch bảng thì backend báo lỗi ngay khi khởi động
- [x] Cơ sở dữ liệu cũ được baseline ở version 1 (không chạy lại V1, không mất dữ liệu)
- [x] Test chạy Flyway trên H2 rồi kiểm tra entity khớp bảng; đã thử trên MySQL với cơ sở dữ liệu trống và cơ sở dữ liệu có sẵn dữ liệu
- [x] Hình ERD 9 bảng (khóa chính, khóa ngoại, bản số) trong `docs/erd.png`, nguồn `docs/erd.mmd`, nhúng vào `docs/DATABASE.md`

### Bản 2.2.0 — chỉ quản trị viên cấp tài khoản
- [x] Bỏ tự đăng ký (`POST /api/auth/register`, trang `/register`): người ngoài không tự tạo tài khoản để xem danh bạ được nữa. Quản trị viên tạo tài khoản ở `/admin/users` (email, họ tên, mật khẩu, vai trò, công ty); không chọn vai trò thì tài khoản nhận vai trò `USER`
- [x] Bắt đổi mật khẩu ở lần đăng nhập đầu: cột `users.must_change_password` (migration `V2`). Tài khoản quản trị viên tạo có cột này = TRUE; đăng nhập xong bị chuyển tới `/doi-mat-khau`, đổi xong về FALSE. Tài khoản đã có trên host giữ FALSE
- [x] Vai trò `USER` chỉ còn quyền xem danh bạ (`GET /api/employees`): bỏ quyền xem tổng quan, xem công ty, xem chi tiết nhân viên. Cơ sở dữ liệu đang chạy được sửa bằng migration `V3`; cơ sở dữ liệu mới do `DatabaseSeeder` tạo đúng ngay từ đầu

## Chưa làm / hạn chế đã biết

- **Ảnh tải lên lưu trên ổ đĩa máy chủ.** Gói miễn phí của Render xóa ổ đĩa mỗi lần deploy hoặc khởi động lại, nên ảnh sẽ mất. Muốn giữ lâu dài cần gắn Render Disk hoặc chuyển sang lưu trữ ngoài (S3, Cloudinary).
- **Chưa giới hạn số lần đăng nhập sai** (chống dò mật khẩu).
- **Chưa có "quên mật khẩu"** qua email; quản trị viên chưa đặt lại được mật khẩu cho người khác.
- **Bắt đổi mật khẩu lần đầu mới chặn ở giao diện**: API vẫn cho tài khoản còn mật khẩu tạm gọi các chức năng khác (người dùng phải tự gọi API mới vượt được).
- **Chưa có test tự động cho frontend** (E2E); hiện kiểm tra thủ công trên trình duyệt.
- Nhân viên (`employees`) chưa liên kết với công ty và tài khoản người dùng.

## Việc phải làm khi deploy

Từ 2.1.0 lên 2.1.1 / 2.2.0: không cần làm gì thêm. Lần khởi động đầu, `common/FlywayBaselineConfig` thấy cơ sở dữ liệu đã có bảng nên tự tạo bảng `flyway_schema_history` và đánh dấu baseline version 1, rồi Flyway chạy V2, V3; dữ liệu giữ nguyên. (Không dùng `baseline-on-migrate` của Flyway vì nó tạo bảng bằng `CREATE TABLE ... SELECT`, TiDB không hỗ trợ — bản đầu tiên deploy lên host bị lỗi khởi động vì vậy.) Từ bản này, đổi cấu trúc bảng phải viết file migration mới (`V2__...sql`).

Từ 2.0.0 lên 2.1.0: không cần làm gì thêm. Hibernate tự tạo bảng `leave_requests`; lần khởi động đầu tự thêm 3 quyền nghỉ phép và cấp cho vai trò HR. Đường dẫn trang quản trị đổi từ `/employees`… sang `/admin/employees`… (link cũ sẽ ra trang 404 của giao diện nhân viên).

### Khi deploy bản 2.0.0 lần đầu

1. (Nên làm) Đặt biến môi trường `ADMIN_EMAIL`, `ADMIN_PASSWORD` trên Render **trước** khi deploy. Nếu không đặt, mật khẩu tạm của tài khoản quản trị được in một lần trong log của Render.
2. (Nên làm) Đặt `JWT_SECRET` (chuỗi ngẫu nhiên ≥ 32 ký tự).
3. Deploy backend và frontend **cùng lúc**: API nhân viên đã đổi (cần đăng nhập, trả dạng phân trang) nên giao diện cũ không dùng được với backend mới.

## Nhật ký quyết định

| Ngày | Quyết định | Lý do |
|:---|:---|:---|
| 2026-11-12 | Giữ dạng trả về "phẳng" (đối tượng trực tiếp, lỗi `{message}`), không bọc `ApiResponse` | Giữ tương thích với contract bản 1.x; frontend đơn giản hơn |
| 2026-11-12 | `PUT /{id}` thay vì `PUT` với id trong body | Theo kiểu đã dùng ở API nhân viên từ bản 1.x; đường dẫn quyền rõ ràng hơn |
| 2026-11-12 | Refresh token gửi trong body và lưu ở `localStorage`, không dùng cookie | Frontend (Vercel) và backend (Render) khác tên miền; cookie bên thứ ba bị Safari và nhiều trình duyệt chặn |
| 2026-11-12 | Refresh token là chuỗi ngẫu nhiên, lưu dạng băm SHA-256, dùng một lần | Thu hồi được từng phiên; lộ cơ sở dữ liệu cũng không dùng lại được token |
| 2026-11-12 | Kiểm tra quyền bằng cách đọc cơ sở dữ liệu mỗi request, không lưu vai trò trong JWT | Đổi quyền có hiệu lực ngay; quy mô nhỏ nên 1 câu truy vấn mỗi request là chấp nhận được |
| 2026-11-12 | `SUPER_ADMIN` luôn có toàn quyền | Tránh trường hợp quản trị viên tự khóa mình khi chỉnh quyền |
| 2026-11-12 | Không có mật khẩu mặc định trong mã nguồn; không đặt `JWT_SECRET` thì sinh khóa ngẫu nhiên | Kho mã có thể công khai; mật khẩu/khóa mặc định là lỗ hổng trên bản host |
| 2026-11-12 | Chỉ cho sắp xếp theo danh sách trường định sẵn | Chặn việc sắp xếp theo `password` để dò dữ liệu; tránh lỗi 500 khi tên trường sai |
| 2026-11-12 | Test dùng H2 trong bộ nhớ | CI chạy được mà không cần dựng MySQL |
| 2026-11-12 | Thêm/sửa trong hộp thoại, một `CrudPage` dùng chung cho mọi trang quản lý | Các trang giống hệt nhau về hành vi; ít mã lặp, giao diện nhất quán |
| 2026-11-26 | Tách 2 layout theo đường dẫn (`/` và `/admin`) thay vì một layout ẩn/hiện menu | Đề bài yêu cầu giao diện riêng cho user và admin; vẫn dùng chung component và phân quyền động |
| 2026-11-26 | "Là quản trị" = có ít nhất một quyền quản lý, không cứng theo tên vai trò | Vai trò tự tạo (ví dụ "Trưởng phòng") được cấp quyền duyệt nghỉ cũng tự vào được `/admin` |
| 2026-11-26 | API đơn của tôi đặt ở `/api/me/leaves` (chỉ cần đăng nhập), API duyệt ở `/api/leaves` (cần quyền) | Nhân viên nào cũng xin nghỉ được mà không cần cấp quyền; người dùng không thể xem đơn của người khác |
| 2026-11-30 | Dùng Flyway, `ddl-auto: validate`, baseline version 1 cho cơ sở dữ liệu cũ | `update` không đổi tên / đổi kiểu cột được và không để lại lịch sử thay đổi; baseline giữ nguyên dữ liệu đang chạy trên host |
| 2026-11-30 | Test dùng chung `V1__init.sql` với MySQL (H2 chế độ MySQL) thay vì `create-drop` | Test kiểm tra luôn file migration khớp với entity |
| 2026-11-30 | Bỏ tự đăng ký, chỉ quản trị viên tạo tài khoản | Hệ thống nội bộ: trên host ai cũng đăng ký được thì xem được danh bạ, email nhân viên |
| 2026-11-30 | Cờ `must_change_password` trong bảng `users`, frontend chặn bằng `RequireAuth` | Đơn giản, đủ cho tài khoản do quản trị viên cấp; chặn thêm ở backend để sau nếu cần |
| 2026-11-30 | Vai trò `USER` chỉ giữ quyền giao diện nhân viên thật sự dùng | Quyền tối thiểu: nhân viên không xem được số liệu tổng quan, danh sách công ty qua API |
| 2026-12-01 | Tự tạo bảng lịch sử Flyway + dòng baseline thay cho `baseline-on-migrate` | `baseline-on-migrate` dùng `CREATE TABLE ... SELECT`, TiDB báo "not implemented yet" nên backend không khởi động được trên host; đã tái hiện và kiểm tra bản sửa trên TiDB v8.5 |
