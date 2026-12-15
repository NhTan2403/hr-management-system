# Tiến độ

> Cập nhật lần cuối: 2026-12-09 — bản 2.12.2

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
- [x] Hình ERD 9 bảng (khóa chính, khóa ngoại, bản số), nhúng vào `docs/DATABASE.md` — nay đã thay bằng ERD V3 (`docs/erd-v3.png` và 5 hình chi tiết, bản 2.11.0); hình cũ lưu ở `docs/erd-lich-su/3_ban-2.2.0_9-bang.png`

### Bản 2.2.0 — chỉ quản trị viên cấp tài khoản
- [x] Bỏ tự đăng ký (`POST /api/auth/register`, trang `/register`): người ngoài không tự tạo tài khoản để xem danh bạ được nữa. Quản trị viên tạo tài khoản ở `/admin/users` (email, họ tên, mật khẩu, vai trò, công ty); không chọn vai trò thì tài khoản nhận vai trò `USER`
- [x] Bắt đổi mật khẩu ở lần đăng nhập đầu: cột `users.must_change_password` (migration `V2`). Tài khoản quản trị viên tạo có cột này = TRUE; đăng nhập xong bị chuyển tới `/doi-mat-khau`, đổi xong về FALSE. Tài khoản đã có trên host giữ FALSE
- [x] Vai trò `USER` chỉ còn quyền xem danh bạ (`GET /api/employees`): bỏ quyền xem tổng quan, xem công ty, xem chi tiết nhân viên. Cơ sở dữ liệu đang chạy được sửa bằng migration `V3`; cơ sở dữ liệu mới do `DatabaseSeeder` tạo đúng ngay từ đầu

### Bản 2.3.0 — Tổ chức (M1) và Hồ sơ nhân sự (M2)
Thiết kế: `docs/DESIGN_V3.md` (ERD 27 bảng, 11 module). Bản này làm 2 module đầu.

Cơ sở dữ liệu
- [x] Migration `V4`: bảng `departments` (cây, trưởng phòng, công ty), `positions` (khung lương), cột hồ sơ trong `users`, 5 bảng con của hồ sơ
- [x] Gộp `employees` vào `users` (ghép theo email, người chưa có tài khoản được tạo tài khoản khóa); bỏ `employees`, `users.age`. Đã chạy thử trên bản sao dữ liệu MySQL 8 và trên TiDB v8.5 (cơ sở dữ liệu giả lập bản 2.2.0: baseline rồi chạy V2 → V4)

Backend
- [x] Phòng ban: CRUD, cây (`/api/departments/tree`), chặn vòng, chặn xóa khi còn phòng con / nhân viên
- [x] Vị trí công việc: CRUD, khung lương, gắn phòng hoặc dùng chung
- [x] Nhân sự (`/api/users`): hồ sơ đầy đủ, lọc theo tình trạng / phòng (gồm phòng con) / vị trí / loại nhân sự, đổi tình trạng (`/status`), cấp lại mật khẩu tạm (`/reset-password`)
- [x] Mục hồ sơ `/api/users/{id}/{kind}` và `/api/me/{kind}` (ngân hàng, học vấn, kinh nghiệm, người phụ thuộc, liên hệ khẩn cấp); `/api/me/profile`; danh bạ `/api/directory` (không có lương, giấy tờ)
- [x] Vai trò `MANAGER` (trưởng phòng) với phạm vi dữ liệu: chỉ thấy phòng mình và cấp dưới, không thấy lương (`security/DataScope`)
- [x] Phòng nhân sự tạo / sửa nhân sự, chỉ gán vai trò `USER`, `MANAGER`
- [x] Quy tắc toàn vẹn khi lưu: công ty theo phòng, vị trí theo phòng, trưởng phòng thuộc phòng, trưởng phòng không đổi phòng / nghỉ việc, lương trong khung, đủ 15 tuổi
- [x] Danh mục quyền chuyển sang `seed/PermissionCatalog` (41 quyền); quyền mới tự cấp cho vai trò mặc định trên cơ sở dữ liệu đang chạy
- [x] Dữ liệu mẫu: 2 công ty, 10 phòng ban, 11 vị trí, 27 nhân viên đủ hồ sơ (mật khẩu từ `SAMPLE_PASSWORD`)
- [x] 52 test tự động (thêm test phòng ban, vị trí, nhân sự, mục hồ sơ, phạm vi trưởng phòng, toàn vẹn tổ chức)

Frontend
- [x] Hồ sơ nhân sự: danh sách theo tab cột, bộ lọc giữ trên URL; trang hồ sơ chi tiết theo tab; form thêm / sửa tự suy ra công ty, lọc vị trí theo phòng, báo khung lương
- [x] Phòng ban, Vị trí công việc, Sơ đồ tổ chức (cả hai giao diện)
- [x] Trang "Của tôi": xem hồ sơ, tự sửa thông tin cá nhân và các mục hồ sơ, đổi mật khẩu
- [x] Danh bạ dạng thẻ, lọc theo phòng; menu quản trị chia nhóm Nhân sự / Tổ chức / Hệ thống
- [x] Rà trên trình duyệt với tài khoản Phòng nhân sự, trưởng phòng, nhân viên; giao diện điện thoại không tràn ngang

### Bản 2.4.0 — Hợp đồng lao động (M3)
- [x] Migration `V5`: bảng `contracts` (số hợp đồng, loại, chức danh, thời hạn, lương, phụ cấp, trạng thái, ngày ký / chấm dứt, thời điểm áp dụng)
- [x] Vòng đời Nháp → Đang hiệu lực → Hết hạn / Đã chấm dứt; kích hoạt, chấm dứt sớm, xóa nháp; số hợp đồng tự cấp `HD<năm>-<số>`
- [x] Quy tắc: thời hạn theo loại (thử việc ≤ 180 ngày, có thời hạn ≤ 36 tháng), chức danh hợp với phòng, lương trong khung, không trùng thời gian với hợp đồng hiệu lực khác, không lập cho người đã nghỉ việc
- [x] Hợp đồng là nguồn của lương, phụ cấp, chức danh, loại nhân sự trong hồ sơ; hồ sơ khóa ba giá trị này khi đã có hợp đồng; nghỉ việc thì chấm dứt hợp đồng
- [x] Job 1 giờ sáng (giờ Việt Nam) và mỗi lần khởi động: áp dụng hợp đồng tới ngày hiệu lực, chuyển hợp đồng quá hạn sang Hết hạn
- [x] Thống kê (đang hiệu lực, thử việc, sắp hết hạn ≤ 30 ngày, hết hạn, nháp, nhân viên chưa có hợp đồng), lọc nhanh, `/api/me/contracts`
- [x] Giao diện: trang Hợp đồng, tab Hợp đồng trong hồ sơ nhân viên và trang "Của tôi", bản in A4 (lưu PDF bằng trình duyệt)
- [x] Dữ liệu mẫu: 72 hợp đồng cho 25 nhân viên (lịch sử thử việc → có thời hạn → không thời hạn, có ca sắp hết hạn, nháp gia hạn, chấm dứt sớm)
- [x] 58 test tự động (thêm 6 test hợp đồng); bộ Postman thêm nhóm hợp đồng
- [x] Rà trên trình duyệt: Phòng nhân sự lập → kích hoạt hợp đồng (hồ sơ đổi lương, chức danh), lỗi lương ngoài khung, form hồ sơ khóa lương; nhân viên xem / in hợp đồng của mình, bị chặn hợp đồng người khác; giao diện điện thoại

### Bản 2.12.2 — Bộ lọc phòng ban theo phạm vi
- [x] Trưởng phòng chỉ thấy trong bộ lọc phòng ban (Hồ sơ nhân sự, Duyệt nghỉ phép, Bảng công, Quyết định, Quỹ phép) phòng mình quản lý và các phòng con; Phòng nhân sự / quản trị viên thấy mọi phòng (`components/useScopedDepartments.js`). Trước đây hiện mọi phòng, chọn phòng khác thì danh sách trống — máy chủ vẫn lọc đúng phạm vi, không lộ dữ liệu

### Bản 2.12.1 — Rà soát toàn bộ trước khi báo cáo
- [x] Rà 11 module với 3 vai trò (Phòng nhân sự / quản trị, Trưởng phòng, Nhân viên) trên cơ sở dữ liệu mới có dữ liệu mẫu, màn hình 375 px: trạng thái tải / lỗi / trống, chữ tiếng Việt, không tràn ngang, phân quyền (Trưởng phòng không thấy lương, không vào kỳ lương / khen thưởng / tài sản / báo cáo / hợp đồng; nhân viên không vào `/admin`)
- [x] Đối chiếu số liệu: công trên bảng công = công trên phiếu lương (26/26 người); báo cáo chi phí = tổng kỳ lương (thu nhập, thực lĩnh, thuế, số người); quỹ phép = đơn nghỉ (đã dùng, đang chờ, còn lại; 24/24 người); còn giữ tài sản thì chặn nghỉ việc; luồng gửi đơn → Trưởng phòng duyệt chạy đúng trên điện thoại
- [x] Sửa (mức vừa): bảng công trên điện thoại — cột tên chiếm gần hết màn hình, nay thu hẹp; trang Tài sản — mỗi dòng tự tải toàn bộ danh sách nhân viên (khoảng 20 lần mỗi lần mở trang), nay chỉ tải khi mở hộp thoại cấp
- Không có lỗi mức cao. Lỗi mức thấp ghi ở mục "Chưa làm / hạn chế đã biết"

### Bản 2.12.0 — Ảnh lưu trong cơ sở dữ liệu
- [x] Migration `V13`: `stored_files`; ảnh tải lên (đại diện, logo) lưu trong cơ sở dữ liệu, xem ở `GET /api/files/{id}` (cần đăng nhập; giao diện tải kèm token) — không còn mất ảnh khi host deploy lại
- [x] Kiểu ảnh xác định theo nội dung tệp; tối đa 1 MB; giao diện tự thu nhỏ ảnh (cạnh dài ≤ 512 px) trước khi tải lên
- [x] Ảnh cũ `/uploads/...` đã mất trên host: giao diện hiện chữ cái đầu của tên thay vì ảnh vỡ
- [x] Chạy thử trên TiDB: V13, lưu và đọc lại ảnh giống hệt; Postman 202 request; ERD hiện hành 30 bảng

Từ 2.11.x lên 2.12.0: Flyway chạy `V13` (thêm `stored_files`). Ảnh cũ dạng `/uploads/...` trên host đã mất từ các lần deploy trước (giao diện hiện chữ cái đầu): tải lại ảnh đại diện / logo cần dùng.

### Bản 2.11.3 — Giới hạn đăng nhập sai
- [x] Sai 5 lần trong 15 phút với cùng email thì khóa đăng nhập 15 phút: 429 kèm thông báo tiếng Việt còn bao nhiêu phút, `retryAfterSeconds`, header `Retry-After`; email không tồn tại cũng vậy (không lộ email); đúng mật khẩu thì xóa bộ đếm
- [x] Đổi được bằng `AUTH_MAX_LOGIN_FAILURES`, `AUTH_LOCK_MINUTES`; 110 test sau khi build sạch (có 3 test khóa / mở khóa / email lạ); Postman 199 request

### Bản 2.11.2 — Chặn mật khẩu tạm ở máy chủ
- [x] Tài khoản còn mật khẩu tạm chỉ gọi được xem thông tin của mình, đổi mật khẩu, đăng xuất, đổi token; API khác trả 403 mã `MUST_CHANGE_PASSWORD` kèm thông báo tiếng Việt (trước đây chỉ chặn ở giao diện)
- [x] 110 test (thêm test chặn mật khẩu tạm); Postman thêm 2 kiểm tra 403 trước bước đổi mật khẩu tạm

### Bản 2.11.1 — Dữ liệu demo an toàn cho host
- [x] Gói dữ liệu mẫu chỉ xét dữ liệu của nhân sự mẫu (không cần bảng trống): thêm được vào cơ sở dữ liệu đã có dữ liệu thật, không sửa / xóa dữ liệu thật, chạy lại không thêm trùng
- [x] Kiểm tra trùng mã trước (phòng ban, vị trí, nhân viên, email, công ty, tài sản): trùng thì bỏ qua cả gói, ghi log; số hợp đồng / quyết định nối tiếp số đang có; ca, ngày lễ đã có thì dùng lại
- [x] Phần bắt buộc (quyền, vai trò, quản trị viên) một transaction; mỗi gói mẫu một transaction riêng, gói lỗi không làm hỏng khởi động
- [x] Chạy thử 2 lần trên cơ sở dữ liệu giả lập host (có dữ liệu thật, mã trùng có chủ ý) và 2 lần với mã phòng ban trùng; 109 test

### Bản 2.11.0 — Tài sản cấp phát (M11)
- [x] Migration `V12`: `assets`, `asset_assignments`
- [x] Danh mục tài sản, cấp cho nhân viên, thu hồi ghi tình trạng (tốt về kho, hỏng, mất), lịch sử cấp phát; tổng nguyên giá theo tình trạng
- [x] Còn giữ tài sản thì không cho nghỉ việc / xóa tài khoản; tài sản có lịch sử không xóa
- [x] Giao diện: trang Tài sản cấp phát, tab Tài sản trong hồ sơ và "Của tôi"; dữ liệu mẫu 13 tài sản
- [x] 8 quyền `ASSET` cho HR (tổng 94); 108 test; Postman 192 request / 360 kiểm tra; đẩy theo 4 đợt

Từ 2.10.0 lên 2.11.0: Flyway chạy `V12` (thêm 2 bảng); tự thêm 8 quyền `ASSET` cho HR.

### Bản 2.10.0 — Nội quy, chính sách, thông báo (M9)
- [x] Migration `V11`: `announcements`, `announcement_reads`
- [x] Phòng nhân sự đăng ngay / hẹn giờ / lưu nháp / gỡ, ghim; nội quy, chính sách có ngày hiệu lực; xem ai đã đọc, ai chưa
- [x] Nhân viên: bảng tin trên trang chủ và trang Bảng tin, xác nhận đã đọc nội quy / chính sách; sửa nội dung nội quy đã đăng thì xác nhận lại
- [x] Dữ liệu mẫu 5 bài; 6 quyền `ANNOUNCEMENT` cho HR (tổng 86); 105 test; Postman 177 request / 331 kiểm tra; đẩy theo 4 đợt

Từ 2.9.0 lên 2.10.0: Flyway chạy `V11` (thêm 2 bảng); tự thêm 6 quyền `ANNOUNCEMENT` cho HR.

### Bản 2.9.0 — Báo cáo (M10)
- [x] 5 báo cáo chỉ đọc: chi phí lương theo tháng / nhóm, cơ cấu nhân sự, biến động và tỷ lệ nghỉ việc, hợp đồng sắp hết hạn, đi trễ theo phòng ban; mỗi báo cáo xuất Excel
- [x] Quyền mới `GET /api/reports/**` cho Phòng nhân sự (tổng 80 quyền); không có migration
- [x] Giao diện: trang Báo cáo 5 tab, biểu đồ SVG tự vẽ (màu đã kiểm tra cho người mù màu), bảng số liệu kèm theo
- [x] 103 test; Postman 164 request / 308 kiểm tra; đẩy theo 3 đợt

Từ 2.8.0 lên 2.9.0: không đổi cơ sở dữ liệu; khi khởi động tự thêm quyền `REPORT` cho HR.

### Bản 2.8.0 — Khen thưởng & vi phạm (M8)
- [x] Migration `V10`: `rewards_disciplines`
- [x] Ghi khen thưởng / vi phạm (Phòng nhân sự), lọc loại / tháng lương / phòng ban, tổng tiền; nhân viên xem của mình
- [x] Nối vào kỳ lương: thưởng cộng thu nhập (tính thuế); vi phạm là bồi thường khấu trừ sau thuế, tối đa 30% (Bộ luật Lao động cấm phạt tiền); kỳ nháp tính lại lấy số mới, kỳ đã chốt không đổi và khóa khoản của tháng đó
- [x] Giao diện: trang Khen thưởng & vi phạm, tab trong hồ sơ và "Của tôi", dòng khấu trừ trên phiếu lương; dữ liệu mẫu 7 mục (vào kỳ lương mẫu đã chốt)
- [x] 99 test; Postman 155 request / 290 kiểm tra; đẩy theo 4 đợt

### Bản 2.7.0 — Lương (M7)
- [x] Migration `V9`: `payroll_periods` (kèm thông số đã dùng), `payslips` (gồm khoản bù bảo hiểm, cách tính thuế)
- [x] Thông số trong `app.payroll.*` (giảm trừ 15,5 / 6,2 triệu, bảo hiểm 10,5% trần 46,8 triệu, phần công ty 21,5%, biểu 5 bậc, khấu trừ 10% từ 5 triệu); kiểm tra khi khởi động
- [x] Kỳ lương: tạo (tính ngay từ bảng công + hồ sơ), tính lại khi nháp, chốt sau cuối tháng, xóa nháp, xuất Excel; phiếu lương của tôi (kỳ đã chốt)
- [x] Quy tắc theo Bộ luật Lao động, Luật BHXH 2024, Luật Thuế TNCN 2025 (xem NGHIEP_VU L10): công không cộng ngày lễ, quy tắc 14 ngày, thử việc / thực tập không đóng bảo hiểm và khấu trừ 10%, người nghỉ việc giữa tháng có phiếu
- [x] Test tính tay cho đủ 5 bậc thuế, bậc 3 có người phụ thuộc và mức trần bảo hiểm, thử việc, quy tắc 14 ngày (96 test); Postman 145 request / 271 kiểm tra
- [x] Giao diện: Kỳ lương, chi tiết kỳ (phiếu chi tiết từng dòng), trang Phiếu lương của nhân viên; dữ liệu mẫu kỳ lương tháng trước đã chốt
- [x] Đẩy theo 4 đợt

### Bản 2.6.0 — Quyết định nhân sự (M4)
- [x] Migration `V8`: bảng `career_decisions`; chặn xóa phòng ban / vị trí / tài khoản còn được quyết định (hoặc hợp đồng) tham chiếu
- [x] Bổ nhiệm, tăng lương, điều chuyển, giáng chức: đề xuất → duyệt (cấp số `QD<năm>-<số>`) → áp dụng vào hồ sơ ngay hoặc bằng job khi tới ngày hiệu lực; từ chối có lý do; nghỉ việc thì hủy
- [x] Quy tắc theo loại, khung lương, vị trí hợp phòng, trưởng phòng, ngày hiệu lực; mỗi loại một đề xuất chờ; không tự duyệt
- [x] Phạm vi: nhân viên tự đề xuất (rút được), Trưởng phòng đề xuất cho phòng mình (không thấy lương cũ), Phòng nhân sự duyệt
- [x] Lịch sử lương từ hợp đồng và quyết định; giao diện: trang Quyết định nhân sự, tab Quá trình công tác (dòng thời gian, biểu đồ lương) ở hồ sơ quản trị và trang "Của tôi"
- [x] Dữ liệu mẫu 7 quyết định khớp với hợp đồng và lương trong hồ sơ
- [x] 82 test tự động (thêm 7); Postman 134 request / 250 kiểm tra đạt trên cơ sở dữ liệu trống; `V8` chạy thử trên MySQL
- [x] Đẩy theo 4 đợt (bảng → API → giao diện quản trị → giao diện nhân viên, dữ liệu mẫu, tài liệu)

### Bản 2.5.1 — Lấy lại tài khoản quản trị
- [x] Biến `ADMIN_RESET_PASSWORD` (cùng `ADMIN_EMAIL`): lúc khởi động đặt lại mật khẩu hoặc tạo tài khoản `SUPER_ADMIN`, bắt đổi mật khẩu, kích hoạt lại, đăng xuất phiên cũ; mỗi giá trị chỉ áp dụng một lần (migration `V7`, bảng `system_settings`); giá trị sai chỉ ghi lỗi vào log
- [x] 4 test (không đặt biến, tài khoản đã có, chưa có, giá trị sai); chạy thử khởi động trên MySQL 8.4

### Bản 2.5.0 — Nghỉ phép (M6) và Chấm công (M5)
- [x] Migration `V6`: `shifts`, `holidays`, `attendances`, `leave_balances`; `users.shift_id`; `leave_requests.working_days`; cấp quyền duyệt đơn cho vai trò `MANAGER` trên cơ sở dữ liệu đang chạy
- [x] Nghỉ phép: số ngày của đơn chỉ tính ngày làm việc; quỹ phép năm 12 ngày + thâm niên, người vào giữa năm theo tháng, thực tập sinh không có; đơn phép năm không vượt số ngày còn có thể xin; duyệt thì trừ quỹ; Trưởng phòng duyệt đơn phòng mình; từ chối bắt buộc lý do; lịch nghỉ của phòng; nghỉ việc tự từ chối đơn đang chờ
- [x] Chấm công: vào / ra ca trên web, tính trễ / sớm / công theo ca; bảng công tháng (Phòng nhân sự toàn bộ, Trưởng phòng phòng mình); thêm / sửa công kèm lý do; xuất Excel (tự tạo tệp `.xlsx`, không thêm thư viện); ca làm việc, ngày lễ
- [x] Không tự sửa công, không tự sửa quỹ phép của chính mình
- [x] Job 1 giờ 5 sáng và lúc khởi động: tạo quỹ phép năm còn thiếu, tính bù số ngày làm việc cho đơn cũ
- [x] Giao diện: trang Chấm công, Nghỉ phép (quỹ phép, xem trước số ngày, lịch nghỉ phòng), trang chủ nhân viên có chấm công hôm nay và phép còn lại; quản trị: Bảng công, Duyệt nghỉ phép (lọc, lịch nghỉ), Quỹ phép năm, Ca làm việc, Ngày lễ; ô Ca làm việc trong hồ sơ
- [x] Dữ liệu mẫu: ngày lễ 2026 – 2027, 3 ca, chấm công từ đầu tháng trước, 19 đơn nghỉ đủ trạng thái
- [x] 71 test tự động (thêm 13: nghỉ phép, chấm công, cách tính công); bộ Postman 117 request / 218 kiểm tra đạt trên cơ sở dữ liệu trống
- [x] Nâng cấp thử từ cơ sở dữ liệu 2.4.0 trên MySQL 8.4 và TiDB v8.5 (kèm đơn nghỉ cũ: phép năm đã duyệt, đơn chờ vắt qua năm mới, đơn phép năm của thực tập sinh): `V6` chạy được, đơn cũ được tính bù số ngày làm việc và trừ đúng quỹ phép, dữ liệu mẫu tạo được trên TiDB
- [x] Rà trên trình duyệt: nhân viên vào ca, gửi đơn vắt qua năm mới (trừ quỹ từng năm), Trưởng phòng chỉ thấy / duyệt đơn phòng mình và xem bảng công phòng mình, Phòng nhân sự sửa công, xem quỹ phép; giao diện điện thoại

## Chưa làm / hạn chế đã biết

- **Ảnh cũ trước 2.12.0 đã mất trên host** (lưu trên ổ đĩa Render, bị xóa khi deploy): người dùng tải lại ảnh đại diện / logo; ảnh mới lưu trong cơ sở dữ liệu. Ảnh không có CDN, lần mở đầu tiên chờ backend thức dậy; đổi ảnh không xóa ảnh cũ.
- **Khóa đăng nhập sai lưu trong bộ nhớ máy chủ:** khởi động lại (Render ngủ / deploy) thì bộ đếm về 0; ai biết email có thể cố tình nhập sai để khóa tài khoản đó 15 phút.
- **Chưa có "quên mật khẩu"** qua email; Phòng nhân sự cấp lại mật khẩu tạm thay thế.
- **Chưa có test tự động cho frontend** (E2E); hiện kiểm tra thủ công trên trình duyệt.
- **(Thấp) Bảng nhiều cột trên điện thoại:** nút thao tác (Duyệt, Sửa, Xóa…) ở cột cuối, phải vuốt ngang bảng mới thấy.
- **(Thấp) Thanh menu giao diện nhân viên trên điện thoại** phải vuốt ngang mới thấy hết mục.
- **(Thấp) Nghỉ buổi sáng rồi vào làm buổi chiều vẫn tính là đi trễ:** người được gán ca Hành chính (hoặc ca sớm) mà vào lúc khoảng 13:00 được ghi trễ khoảng 290 phút so với giờ vào ca của mình và công 0,5. Đã kiểm tra: không phải lỗi gán sai ca (người ca sớm được tính theo giờ vào ca sớm, đúng ca được gán); đây là quy tắc hiện tại — hệ thống chưa có "nghỉ nửa ngày có phép", nên các lần này làm báo cáo đi trễ cao hơn thực tế. Hướng sửa: thêm đơn nghỉ nửa ngày, hoặc Phòng nhân sự sửa công kèm lý do.
- **(Thấp) Quyết định tăng lương do Trưởng phòng lập** hiện "Lương: ẩn → thành …" xuống dòng lủng củng trên điện thoại.
- **Đơn phép năm cũ của thực tập sinh còn chờ duyệt** không duyệt được nữa (thực tập sinh không có phép năm): Phòng nhân sự từ chối và hướng dẫn gửi lại đơn nghỉ không lương.
- **Ngày lễ năm sau phải nhập tay;** thêm / xóa ngày lễ không tính lại đơn đã gửi.
- **Chấm công chỉ trên web,** chưa có ca qua nửa đêm, làm thêm giờ, nghỉ nửa ngày.

## Việc phải làm khi deploy

### Bật dữ liệu demo trên host (2.11.0 trở lên)

Seeder demo an toàn với dữ liệu thật: chỉ thêm, không sửa / xóa; trùng mã thì bỏ qua cả gói và ghi log; mỗi gói một transaction, gói lỗi không làm hỏng khởi động; chạy lại không thêm trùng (chi tiết: `docs/DATABASE.md`, mục dữ liệu khởi tạo, bước 4–12).

1. Trước khi bật: mở trang quản trị trên host, xem mã phòng ban, vị trí, nhân viên đang có có trùng danh sách mã mẫu (`DATABASE.md` bước 4) không. Trùng thì gói tổ chức – nhân sự bị bỏ qua (cả bộ demo không vào) — đổi mã dữ liệu thật, hoặc báo để đổi mã mẫu.
2. Render → service backend → Environment, thêm:
   - `SEED_SAMPLE_DATA` = `true`
   - `SAMPLE_PASSWORD` = mật khẩu chung cho các tài khoản mẫu `@saomai.vn` (tự chọn, nên dài ít nhất 8 ký tự). Không đặt thì tài khoản mẫu chưa đăng nhập được.
3. Lưu → Render deploy lại. Xem log: các dòng "Đã thêm …" của từng gói; "Bỏ qua …" kèm lý do nếu có.
4. Đăng nhập thử bằng tài khoản mẫu (ví dụ `maianh.tran@saomai.vn` — Phòng nhân sự, `thanh.nguyen@saomai.vn` — Giám đốc) với mật khẩu ở bước 2.
5. Sau khi đã có dữ liệu: **nên xóa** `SEED_SAMPLE_DATA` (hoặc đặt `false`). Để `true` cũng không thêm trùng, nhưng mỗi lần khởi động lại sẽ thêm kỳ lương tháng trước khi sang tháng mới và chạy lại các bước kiểm tra. Giữ `SAMPLE_PASSWORD` nếu còn dùng tài khoản mẫu (đổi biến này **không** đổi mật khẩu tài khoản đã tạo).

Từ 2.7.0 lên 2.8.0: Flyway chạy `V10` (thêm `rewards_disciplines`); tự thêm 5 quyền `REWARD` cho HR. Cách tính khấu trừ trên phiếu lương đổi (trừ sau thuế, tối đa 30%); kỳ đã chốt giữ nguyên, kỳ nháp bấm Tính lại.

Từ 2.6.0 lên 2.7.0: Flyway chạy `V9` (thêm `payroll_periods`, `payslips`); tự thêm 7 quyền `PAYROLL` cho HR. Thông số lương mặc định theo quy định 2026; muốn đổi đặt biến `PAYROLL_*` (xem `application.yml`). Có `SEED_SAMPLE_DATA=true` thì thêm kỳ lương mẫu tháng trước (đã chốt) khi chưa có kỳ nào.

Từ 2.5.1 lên 2.6.0: Flyway chạy `V8` (thêm bảng `career_decisions`); lần khởi động đầu tự thêm 4 quyền `DECISION` cho HR (Trưởng phòng: xem, đề xuất). Có `SEED_SAMPLE_DATA=true` thì thêm quyết định mẫu khi bảng còn trống.

Từ 2.5.0 lên 2.5.1: Flyway chạy `V7` (thêm bảng `system_settings`). Không có tài khoản quản trị dùng được thì làm theo README mục "Không còn đăng nhập được tài khoản quản trị"; nên đặt luôn `JWT_SECRET`.

Từ 2.4.0 lên 2.5.0: Flyway chạy `V6` (thêm 4 bảng, 2 cột, cấp cho `MANAGER` quyền xem và duyệt đơn nghỉ; không đổi dữ liệu cũ). Lần khởi động đầu tự tạo ca `HC` nếu chưa có ca, tính bù số ngày làm việc cho đơn nghỉ cũ, tạo quỹ phép năm nay cho nhân viên đang làm. Có `SEED_SAMPLE_DATA=true` thì thêm ngày lễ, ca, chấm công và đơn nghỉ mẫu (chỉ khi chưa có dòng chấm công nào). Phòng nhân sự nên kiểm tra danh mục ngày lễ năm sau. Nên sao lưu cơ sở dữ liệu trước.

Từ 2.3.0 lên 2.4.0: Flyway chạy `V5` (thêm bảng `contracts`, không đụng dữ liệu cũ). Nhân viên chưa có hợp đồng nào vẫn sửa lương trực tiếp được cho tới khi có hợp đồng đầu tiên. Có `SEED_SAMPLE_DATA=true` thì lần khởi động đầu thêm hợp đồng mẫu cho nhân viên mẫu.

Từ 2.2.0 lên 2.3.0: lần khởi động đầu Flyway chạy `V4`, chuyển dữ liệu `employees` sang `users` rồi bỏ bảng `employees`. **Nên sao lưu cơ sở dữ liệu trước.** Người trong `employees` chưa có tài khoản được tạo tài khoản chưa đăng nhập được: Phòng nhân sự vào hồ sơ của họ, bấm "Cấp lại mật khẩu tạm". Deploy backend và frontend cùng lúc (API `/api/employees` đã bỏ). Muốn có dữ liệu mẫu trên host: đặt `SEED_SAMPLE_DATA=true` và `SAMPLE_PASSWORD`.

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
| 2026-12-08 | Gộp hồ sơ nhân viên vào `users`, không tách bảng `employees` | Một người một nguồn dữ liệu (danh bạ, đơn nghỉ, tổng quan đọc cùng chỗ); dữ liệu nhạy cảm vẫn được bảo vệ ở tầng API (ẩn lương, danh bạ chỉ trả trường công khai). Xem `DESIGN_V3.md` mục 5c |
| 2026-12-08 | Tiền lưu `BIGINT` (đồng) | VNĐ không có phần lẻ; tránh sai số làm tròn của số thực |
| 2026-12-08 | Phạm vi "xem toàn bộ" = SUPER_ADMIN hoặc có quyền `POST /api/users` | Bám theo quyền động thay vì tên vai trò; vai trò tự tạo có quyền thêm nhân sự cũng được xem toàn bộ |
| 2026-12-08 | Đổi tình trạng làm việc qua `PUT /api/users/{id}/status` thay cho xóa / khóa tài khoản | Giữ hồ sơ người đã nghỉ (lịch sử, đơn nghỉ), cho phép nhận lại |
| 2026-12-09 | `departments.manager_id` có thể trống; trưởng phòng phải thuộc phòng | Tạo phòng trước, thêm nhân viên rồi mới chọn trưởng phòng; tránh trưởng phòng "ngoài phòng" làm sai phạm vi dữ liệu |
| 2026-12-09 | Công ty của nhân viên suy ra từ phòng ban | Tránh nhân viên thuộc công ty A nhưng ngồi ở phòng của công ty B |
| 2026-12-09 | Kích hoạt là bước riêng (Nháp → Đang hiệu lực), không ghi đè hợp đồng đã ký | Hợp đồng đã ký là văn bản pháp lý: không sửa, chỉ chấm dứt và lập mới; nháp cho phép chuẩn bị trước (gia hạn) |
| 2026-12-09 | Thêm cột `contracts.applied_at` ngoài thiết kế | Kích hoạt trước ngày hiệu lực thì chưa được đổi lương trong hồ sơ; cột này cho job biết hợp đồng nào đã chép, chạy lại không đổi gì |
| 2026-12-09 | Job hợp đồng chạy cả lúc khởi động, theo giờ Việt Nam | Gói miễn phí trên host ngủ khi không dùng nên có thể bỏ lỡ 1 giờ sáng; máy chủ chạy giờ UTC |
| 2026-12-09 | Bản in / PDF dựng ở giao diện (in của trình duyệt) thay cho `GET /api/contracts/{id}/pdf` | Không thêm thư viện PDF và phông tiếng Việt cho backend; người dùng vẫn lưu được PDF; quyền `/pdf` trong thiết kế được thay bằng `PUT /api/contracts/{id}/*` (kích hoạt, chấm dứt) |
| 2026-12-09 | Nghỉ việc tự chấm dứt hợp đồng đang hiệu lực | Tránh hợp đồng "đang hiệu lực" của người đã nghỉ làm sai thống kê và kỳ lương sau này |
| 2026-12-09 | `leave_balances.used_days` luôn tính lại từ đơn phép năm đã duyệt, Phòng nhân sự chỉ sửa số được cấp | Một nguồn sự thật: không lệch giữa quỹ và đơn; phép thưởng / phép năm cũ chuyển sang thì cộng vào số được cấp |
| 2026-12-09 | Đơn chờ duyệt "giữ chỗ" trong quỹ khi gửi đơn mới; lúc duyệt chỉ so với số đã dùng | Không gửi chồng nhiều đơn vượt quỹ; đơn đang chờ vẫn duyệt được dù đơn khác cũng đang chờ |
| 2026-12-09 | Thâm niên tính tới ngày 1/1 của năm; người vào giữa năm tính theo số tháng còn lại, kể cả tháng vào làm | Số ngày cố định cả năm, dễ giải thích; tránh quỹ đổi giữa năm |
| 2026-12-09 | Thêm `POST /api/attendances` ngoài thiết kế | Ngày nhân viên quên chấm chưa có dòng để `PUT`; tách thêm / sửa cho rõ, cả hai bắt buộc lý do |
| 2026-12-09 | Trưởng phòng được xem và duyệt đơn nghỉ (`V6` cấp quyền cho vai trò đã có) | Thiết kế V3 giao duyệt đơn phòng mình cho Trưởng phòng; bộ khởi tạo không cấp lại quyền đã có từ trước nên phải cấp bằng migration |
| 2026-12-09 | Không tự sửa công, không tự sửa quỹ phép của chính mình | Giống quy tắc không tự duyệt đơn: người sửa dữ liệu chấm công / phép phải là người khác |
| 2026-12-09 | Không cho vào ca ngày cuối tuần, ngày lễ, ngày có đơn nghỉ đã duyệt | Bảng công không bị cộng trùng; làm bù ngày nghỉ (nếu có) do Phòng nhân sự xử lý |
| 2026-12-09 | Tự tạo tệp Excel (`common/XlsxWriter`) thay vì thêm Apache POI | Bảng công chỉ cần chữ, số, dòng đậm; tránh thêm thư viện lớn cho backend; dùng lại cho bảng lương, báo cáo |
| 2026-12-09 | Vi phạm có tiền = bồi thường thiệt hại khấu trừ vào lương: trừ sau thuế, tối đa 30% lương thực trả; không giảm thu nhập tính thuế | Bộ luật Lao động 2019 cấm phạt tiền thay kỷ luật (Điều 127), cho khấu trừ bồi thường tối đa 30% (Điều 102, 129); thiết kế V3 để "phạt" trừ trước thuế — đã sửa theo luật |
| 2026-12-15 | Ảnh lưu trong cơ sở dữ liệu (MEDIUMBLOB) thay vì Cloudinary | Không cần tài khoản dịch vụ ngoài, sao lưu cùng dữ liệu; ảnh đã thu nhỏ ở trình duyệt nên dung lượng nhỏ. Đổi lại: không có CDN, ảnh đi qua backend |
| 2026-12-10 | Dữ liệu mẫu xét theo nhân sự mẫu thay vì "bảng còn trống"; trùng mã thì bỏ qua cả gói | Host đã có dữ liệu thật (admin, vài nhân sự): điều kiện bảng trống làm mất gần hết bộ demo, còn chèn mã cố định thì có thể trùng và làm hỏng khởi động |
| 2026-12-10 | Cột nguyên giá tên `purchase_value` (thiết kế V3 ghi `value`) | `value` là từ khóa của H2 dùng khi chạy test |
| 2026-12-10 | Thu hồi ghi tình trạng tốt / hỏng / mất; bồi thường ghi riêng ở Khen thưởng & vi phạm | Không trừ tiền tự động khi hỏng / mất: phải xác định lỗi và lập biên bản theo Bộ luật Lao động |
| 2026-12-10 | Nội quy / chính sách có xác nhận đã đọc; sửa nội dung thì xác nhận lại | Bộ luật Lao động buộc thông báo nội quy tới người lao động; lượt đọc của bản cũ không chứng minh đã biết bản mới |
| 2026-12-10 | Không chặn ngày hiệu lực trước ngày đăng | Nội quy đang áp dụng từ trước vẫn cần đưa lên hệ thống với ngày hiệu lực gốc |
| 2026-12-09 | Biểu đồ báo cáo tự vẽ bằng SVG, không thêm thư viện biểu đồ | Chỉ cần cột và thanh ngang; giữ gói giao diện nhỏ, dùng chung kiểu với biểu đồ lương đã có |
| 2026-12-09 | `payroll_month` là chuỗi `YYYY-MM`, không khóa ngoại tới kỳ lương; khóa khoản khi kỳ của tháng đó đã chốt | Ghi thưởng / phạt trước khi lập kỳ; vẫn bảo đảm kỳ đã chốt không đổi |
| 2026-12-09 | Công thực = công chấm + phép năm, không cộng ngày lễ | Công chuẩn đã trừ ngày lễ; cộng ngày lễ vào tử số sẽ vượt mẫu số. Luật chỉ bắt buộc hưởng nguyên lương ngày lễ, cách quy đổi do doanh nghiệp chọn (thiết kế V3 ghi cộng ngày lễ — đã sửa cho khớp) |
| 2026-12-09 | Thử việc / thực tập không đóng bảo hiểm, được trả thêm phần công ty đóng, thuế khấu trừ 10% | Luật BHXH 2024, Điều 168 Bộ luật Lao động; thiết kế V3 ghi 10,5% cho mọi người — đã sửa theo quy định |
| 2026-12-09 | Tính phiếu cho cả người nghỉ việc giữa tháng | Người lao động được trả lương các ngày đã làm (Điều 48 Bộ luật Lao động); thiết kế V3 chỉ ghi ACTIVE / ON_LEAVE |
| 2026-12-09 | Thông số thuế / bảo hiểm trong cấu hình và lưu vào từng kỳ; thêm cột ngoài thiết kế (`employer_insurance_rate`, `insurance_salary_cap`, `flat_tax_*`, `insurance_allowance`, `tax_method`, `calculated_at`) | Luật đổi thì sửa cấu hình, không sửa code; kỳ đã chốt vẫn giải thích được bằng thông số lúc tính |
| 2026-12-09 | Chỉ chốt kỳ sau ngày cuối tháng; kỳ tháng hiện tại tạo được để xem trước | Tránh chốt khi bảng công chưa đủ |
| 2026-12-09 | Quyết định chụp lại giá trị cũ cả lúc lập và lúc duyệt; ngày hiệu lực không trước quyết định đã áp dụng gần nhất | Giữa lúc lập và lúc duyệt hồ sơ có thể đổi (quyết định khác); kiểm tra theo giá trị mới nhất để không "tăng lương" thành giảm lương; cấm hồi tố trước quyết định đã áp dụng để lịch sử lương không đảo thứ tự |
| 2026-12-09 | Trưởng phòng đề xuất được nhưng không thấy lương hiện tại | Thiết kế V3 không cho Trưởng phòng xem lương; Trưởng phòng chỉ thấy mức lương mình đề xuất |
| 2026-12-09 | Rút đề xuất qua `DELETE /api/me/decisions/{id}` (người lập), không thêm quyền xóa chung | Chỉ người lập mới có lý do rút; quyết định đã xử lý là hồ sơ, không xóa |
| 2026-12-09 | Chặn xóa phòng ban / vị trí / tài khoản còn được quyết định hoặc hợp đồng tham chiếu | Trước đây xóa vị trí đã có trong hợp đồng ra lỗi 500 (khóa ngoại); lịch sử nhân sự phải giữ |
| 2026-12-09 | Đặt lại mật khẩu quản trị bằng biến `ADMIN_RESET_PASSWORD`, mỗi giá trị chỉ áp dụng một lần | Cơ sở dữ liệu có người dùng từ bản cũ chưa từng có tài khoản quản trị; host không có cửa sổ dòng lệnh. Gói miễn phí ngủ / thức liên tục nên nếu áp dụng mỗi lần khởi động, quên xóa biến sẽ đặt lại mật khẩu vừa đổi; lưu chuỗi băm của giá trị đã dùng để chặn việc đó |
| 2026-12-09 | H2 trong test bật `NON_KEYWORDS=YEAR,MONTH` | Giữ tên cột `year`, `month` như thiết kế (`leave_balances`, `payroll_periods`); MySQL / TiDB không coi đây là từ khóa cấm |
