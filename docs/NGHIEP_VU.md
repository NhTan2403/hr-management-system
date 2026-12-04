# Nghiệp vụ, phạm vi và giới hạn

Mô tả các luồng nghiệp vụ của bản 2.2.0, quy tắc hệ thống đang kiểm tra, phạm vi và những giới hạn hiện tại. Chi tiết API ở [API_CONTRACT.md](API_CONTRACT.md), bảng dữ liệu ở [DATABASE.md](DATABASE.md).

## 1. Tác nhân

Mỗi tác nhân ứng với một vai trò tạo sẵn. Quản trị viên có thể tạo thêm vai trò và chỉnh quyền của từng vai trò (luồng L4).

| Tác nhân | Vai trò | Làm được gì |
|:---|:---|:---|
| Nhân viên | `USER` | Đăng nhập, đổi mật khẩu (bắt buộc ở lần đầu), cập nhật hồ sơ cá nhân và ảnh đại diện; gửi, theo dõi, rút đơn nghỉ của mình; xem danh bạ nhân viên. Dùng giao diện nhân viên `/` |
| Phòng nhân sự | `HR` | Mọi việc của Nhân viên; thêm / sửa / xóa / tìm hồ sơ nhân viên; xem và duyệt / từ chối đơn nghỉ; xem tổng quan; xem công ty và tài khoản. Dùng được cả giao diện quản trị `/admin` |
| Quản trị viên | `SUPER_ADMIN` | Toàn quyền: mọi việc của Phòng nhân sự; tạo tài khoản và quản lý người dùng; quản lý công ty, vai trò, quyền |

Ai có ít nhất một quyền quản lý (thêm nhân viên, thêm công ty, xem đơn nghỉ, người dùng, vai trò hoặc quyền) thì vào được giao diện quản trị; còn lại chỉ dùng giao diện nhân viên ([`AuthContext.jsx`](../frontend/src/auth/AuthContext.jsx)).

## 2. Luồng nghiệp vụ

### L1. Cấp tài khoản và đăng nhập lần đầu

```mermaid
sequenceDiagram
    actor QTV as Quản trị viên
    actor NV as Nhân viên
    participant GD as Giao diện
    participant HT as Hệ thống

    QTV->>HT: Tạo tài khoản (email, họ tên, mật khẩu tạm, vai trò, công ty)
    HT->>HT: Kiểm tra email chưa dùng, không chọn vai trò thì gán USER
    HT-->>QTV: Tài khoản mới, "phải đổi mật khẩu" = đúng
    QTV-->>NV: Gửi email và mật khẩu tạm (ngoài hệ thống)
    NV->>GD: Đăng nhập bằng mật khẩu tạm
    GD->>HT: Kiểm tra email, mật khẩu
    HT-->>GD: Phiên đăng nhập + thông tin người dùng
    GD->>NV: Chuyển tới trang "Đổi mật khẩu lần đầu" (mọi trang khác bị chặn)
    NV->>GD: Nhập mật khẩu tạm và mật khẩu mới
    GD->>HT: Đổi mật khẩu
    HT-->>GD: Phiên mới, "phải đổi mật khẩu" = sai
    GD->>NV: Vào giao diện theo quyền: /admin (có quyền quản lý) hoặc / (nhân viên)
```

- Không có tự đăng ký: mọi tài khoản do quản trị viên tạo ở trang Người dùng.
- Tài khoản quản trị đầu tiên được tạo tự động ở lần chạy đầu (xem [README](../README.md#đăng-nhập-lần-đầu)) và không bị bắt đổi mật khẩu.
- Code chính: [`user/UserService.java`](../backend/src/main/java/vn/stu/mvp/user/UserService.java) (`create`), [`auth/AuthService.java`](../backend/src/main/java/vn/stu/mvp/auth/AuthService.java) (`login`, `changePassword`), [`auth/Guards.jsx`](../frontend/src/auth/Guards.jsx) (`RequireAuth`), [`auth/FirstPasswordPage.jsx`](../frontend/src/auth/FirstPasswordPage.jsx), [`user/UserPage.jsx`](../frontend/src/user/UserPage.jsx).

### L2. Xin nghỉ phép

```mermaid
sequenceDiagram
    actor NV as Nhân viên
    actor DS as Người duyệt (Phòng nhân sự / Quản trị viên)
    participant HT as Hệ thống

    NV->>HT: Gửi đơn (loại nghỉ, từ ngày, đến ngày, lý do)
    HT->>HT: Kiểm tra quy tắc QT-N1 … QT-N4
    alt Vi phạm quy tắc
        HT-->>NV: Báo lỗi, không lưu
    else Hợp lệ
        HT-->>NV: Đơn ở trạng thái Chờ duyệt
    end
    opt Nhân viên đổi ý (khi còn Chờ duyệt)
        NV->>HT: Rút đơn
        HT-->>NV: Đơn bị xóa
    end
    DS->>HT: Xem danh sách đơn, lọc theo trạng thái / người gửi
    DS->>HT: Duyệt hoặc Từ chối, kèm ghi chú (không bắt buộc)
    HT->>HT: Kiểm tra QT-N6, QT-N7, ghi người duyệt và thời điểm
    HT-->>DS: Đơn Đã duyệt / Bị từ chối
    NV->>HT: Xem đơn của tôi và số đơn theo trạng thái
    HT-->>NV: Kết quả, ghi chú và tên người duyệt
```

Trạng thái của một đơn nghỉ:

```mermaid
stateDiagram-v2
    [*] --> ChoDuyet: Nhân viên gửi đơn hợp lệ
    ChoDuyet --> DaDuyet: Người duyệt bấm Duyệt
    ChoDuyet --> BiTuChoi: Người duyệt bấm Từ chối
    ChoDuyet --> [*]: Nhân viên rút đơn (đơn bị xóa)
    DaDuyet --> [*]
    BiTuChoi --> [*]
    ChoDuyet: Chờ duyệt (PENDING)
    DaDuyet: Đã duyệt (APPROVED)
    BiTuChoi: Bị từ chối (REJECTED)
```

- Loại nghỉ: phép năm (`ANNUAL`), ốm (`SICK`), không lương (`UNPAID`). Số ngày của đơn tính cả thứ Bảy, Chủ nhật.
- Đơn đã duyệt hoặc bị từ chối là trạng thái cuối, không xử lý lại.
- Code chính: [`leave/LeaveService.java`](../backend/src/main/java/vn/stu/mvp/leave/LeaveService.java) (`create`, `cancel`, `review`), [`leave/LeaveController.java`](../backend/src/main/java/vn/stu/mvp/leave/LeaveController.java), giao diện [`leave/MyLeavesPage.jsx`](../frontend/src/leave/MyLeavesPage.jsx), [`leave/LeaveReviewPage.jsx`](../frontend/src/leave/LeaveReviewPage.jsx).

### L3. Quản lý danh mục: nhân viên, công ty, người dùng, tổng quan

```mermaid
flowchart LR
    A[Người dùng mở trang quản lý] --> B{Có quyền xem?}
    B -- Không --> X[Trang 403]
    B -- Có --> C[Danh sách: phân trang, tìm kiếm, sắp xếp]
    C --> D{Thao tác}
    D -- Thêm / Sửa --> E[Hộp thoại nhập liệu]
    E --> F{Dữ liệu hợp lệ, không trùng?}
    F -- Không --> G[Báo lỗi dưới từng ô]
    F -- Có --> H[Lưu, cập nhật danh sách]
    D -- Xóa --> I[Hỏi xác nhận] --> J[Xóa, cập nhật danh sách]
```

- Nút Thêm / Sửa / Xóa chỉ hiện khi vai trò có quyền tương ứng.
- **Hồ sơ nhân viên** (Phòng nhân sự): mã nhân viên, họ tên, email, phòng ban, chức vụ, ngày vào làm. Danh bạ ở giao diện nhân viên đọc từ đây (chỉ xem).
- **Công ty** (Quản trị viên): tên, mô tả, địa chỉ, logo.
- **Người dùng** (Quản trị viên): tài khoản đăng nhập, công ty, vai trò; tạo mới theo L1.
- **Tổng quan** (Phòng nhân sự, Quản trị viên): số nhân viên, tài khoản, công ty, vai trò, quyền, số đơn chờ duyệt, số nhân viên theo phòng ban.
- Code chính: [`employee/`](../backend/src/main/java/vn/stu/mvp/employee), [`company/`](../backend/src/main/java/vn/stu/mvp/company), [`user/`](../backend/src/main/java/vn/stu/mvp/user), [`dashboard/DashboardController.java`](../backend/src/main/java/vn/stu/mvp/dashboard/DashboardController.java); giao diện dùng chung [`components/CrudPage.jsx`](../frontend/src/components/CrudPage.jsx).

### L4. Phân quyền động

```mermaid
flowchart TD
    R[Request có token] --> P{Đường dẫn công khai?}
    P -- Có --> OK[Cho qua]
    P -- Không --> T{Token hợp lệ?}
    T -- Không --> E401[401: chưa đăng nhập / hết phiên]
    T -- Có --> M{Chức năng cá nhân?<br/>/api/me/**, /api/auth/**, /api/files}
    M -- Có --> OK
    M -- Không --> Q[Đọc vai trò và quyền của người gọi từ CSDL]
    Q --> S{Có vai trò SUPER_ADMIN<br/>hoặc một quyền khớp method + đường dẫn?}
    S -- Có --> OK
    S -- Không --> E403[403: không có quyền]
```

- Mỗi quyền là một cặp (phương thức, đường dẫn), ví dụ `PUT /api/leaves/{id}/*` = duyệt / từ chối đơn. Vai trò gồm nhiều quyền; người dùng có thể giữ nhiều vai trò.
- Vai trò và quyền được đọc lại ở **mỗi request**, nên quản trị viên đổi quyền là có hiệu lực ngay, người dùng không cần đăng nhập lại.
- Giao diện dùng cùng danh sách quyền để ẩn / hiện menu và nút.
- Code chính: [`security/PermissionAuthorizationManager.java`](../backend/src/main/java/vn/stu/mvp/security/PermissionAuthorizationManager.java), [`security/SecurityConfig.java`](../backend/src/main/java/vn/stu/mvp/security/SecurityConfig.java), quyền mặc định [`seed/DatabaseSeeder.java`](../backend/src/main/java/vn/stu/mvp/seed/DatabaseSeeder.java), giao diện [`role/RolePage.jsx`](../frontend/src/role/RolePage.jsx), [`permission/PermissionPage.jsx`](../frontend/src/permission/PermissionPage.jsx).

### L5. Phiên đăng nhập

```mermaid
sequenceDiagram
    actor ND as Người dùng
    participant GD as Giao diện
    participant HT as Hệ thống

    ND->>GD: Đăng nhập
    GD->>HT: Email, mật khẩu
    HT-->>GD: Access token (15 phút) + refresh token (7 ngày)
    loop Dùng hệ thống
        GD->>HT: Request kèm access token
        alt Access token hết hạn (401)
            GD->>HT: Đổi refresh token
            HT->>HT: Xóa refresh token cũ (chỉ dùng một lần)
            HT-->>GD: Cặp token mới
            GD->>HT: Gửi lại request
        end
    end
    ND->>GD: Đăng xuất
    GD->>HT: Hủy refresh token
    Note over GD,HT: Đổi mật khẩu: hủy mọi refresh token của người đó,<br/>thiết bị đang dùng nhận cặp token mới
```

- Refresh token lưu trong CSDL dưới dạng băm SHA-256; dùng lại token đã đổi → 401, phải đăng nhập lại.
- Refresh token hết hạn được dọn mỗi ngày lúc 3 giờ sáng.
- Code chính: [`auth/AuthService.java`](../backend/src/main/java/vn/stu/mvp/auth/AuthService.java), [`security/JwtService.java`](../backend/src/main/java/vn/stu/mvp/security/JwtService.java), giao diện [`config/api.js`](../frontend/src/config/api.js) (tự đổi token).

## 3. Quy tắc nghiệp vụ đang được kiểm tra

| Mã | Quy tắc | Nơi kiểm tra |
|:--:|:---|:---|
| QT-T1 | Email đăng nhập không trùng; lưu chữ thường; không đổi sau khi tạo | `UserService.create` |
| QT-T2 | Tài khoản mới không chọn vai trò thì nhận vai trò `USER` | `UserService.create` |
| QT-T3 | Tài khoản do quản trị viên tạo phải đổi mật khẩu tạm ở lần đăng nhập đầu | Cờ `must_change_password`: đặt ở `UserService.create`, tắt ở `AuthService.changePassword`; chặn ở `Guards.jsx` (`RequireAuth`) |
| QT-T4 | Mật khẩu 8–72 ký tự; lưu dạng băm BCrypt, không bao giờ trả ra API | `UserCreateRequest`, `AuthDtos.ChangePasswordRequest`, `UserResponse` |
| QT-T5 | Đổi mật khẩu phải nhập đúng mật khẩu hiện tại | `AuthService.changePassword` |
| QT-T6 | Không tự xóa tài khoản đang đăng nhập; không tự gỡ vai trò `SUPER_ADMIN` của mình; luôn còn ít nhất một tài khoản `SUPER_ADMIN` | `UserService.update`, `UserService.delete` |
| QT-V1 | Tên vai trò chỉ gồm chữ không dấu, số, gạch dưới; lưu CHỮ HOA; không trùng | `RoleRequest`, `RoleService` |
| QT-V2 | Vai trò `SUPER_ADMIN` không đổi tên, không xóa được | `RoleService.update`, `RoleService.delete` |
| QT-V3 | Mỗi quyền là một cặp (phương thức, đường dẫn) không trùng; phương thức là GET / POST / PUT / PATCH / DELETE | `PermissionRequest`, `PermissionService` |
| QT-H1 | Mã nhân viên không trùng; hồ sơ phải có mã, họ tên, email đúng định dạng, phòng ban | `EmployeeRequest`, `EmployeeService` |
| QT-C1 | Xóa công ty không xóa tài khoản, chỉ bỏ liên kết công ty | `CompanyService.delete` |
| QT-C2 | Xóa vai trò thì gỡ vai trò đó khỏi mọi tài khoản; xóa quyền thì gỡ khỏi mọi vai trò | `RoleService.delete`, `PermissionService.delete` |
| QT-N1 | Ngày kết thúc không trước ngày bắt đầu | `LeaveService.create` |
| QT-N2 | Không xin nghỉ cho ngày đã qua | `LeaveService.create` |
| QT-N3 | Mỗi đơn tối đa 30 ngày | `LeaveService.create` |
| QT-N4 | Không có hai đơn Chờ duyệt / Đã duyệt trùng khoảng ngày | `LeaveService.create` (`LeaveRequestRepository.overlaps`) |
| QT-N5 | Chỉ rút được đơn của mình khi còn Chờ duyệt | `LeaveService.cancel` |
| QT-N6 | Đơn đã duyệt hoặc bị từ chối không xử lý lại | `LeaveService.review` |
| QT-N7 | Không tự duyệt đơn của chính mình | `LeaveService.review` |
| QT-F1 | Ảnh chỉ nhận jpg, jpeg, png, gif, webp; tối đa 5 MB; thư mục `avatars` hoặc `logos` | `FileStorageService.store` |

Danh sách có phân trang chỉ cho sắp xếp theo các trường khai báo sẵn (`SORTABLE` trong từng service); trường khác bị từ chối.

## 4. Phạm vi

- Tài khoản: quản trị viên cấp, đổi mật khẩu lần đầu, đăng nhập / đăng xuất, hồ sơ cá nhân, ảnh đại diện.
- Phân quyền theo vai trò, cấu hình trên giao diện, có hiệu lực ngay.
- Hồ sơ nhân viên và danh bạ.
- Công ty thành viên.
- Đơn nghỉ phép: gửi, rút, duyệt, từ chối, theo dõi.
- Trang tổng quan số liệu.
- Hai giao diện: nhân viên (`/`) và quản trị (`/admin`), dùng được trên máy tính và điện thoại.

## 5. Ngoài phạm vi

- Tuyển dụng.
- Chấm công.
- Theo dõi số ngày phép còn lại.
- Lương, thuế thu nhập cá nhân, bảo hiểm.
- Hợp đồng lao động.
- KPI, đánh giá, đào tạo.
- Sơ đồ phòng ban, chức danh chi tiết (phòng ban, chức vụ chỉ là thông tin trong hồ sơ).

## 6. Giới hạn hiện tại

- **Hồ sơ nhân viên (`employees`) tách riêng khỏi tài khoản (`users`).** Một người có tài khoản và có hồ sơ thì họ tên, email nằm ở hai bảng, phải nhập hai lần và có thể lệch nhau. Đơn nghỉ gắn với tài khoản nên người duyệt không thấy phòng ban của người gửi. Phòng ban, chức vụ là chữ nhập tự do: gõ khác nhau là thành phòng khác.
- **Bắt đổi mật khẩu lần đầu mới chặn ở giao diện.** Gọi thẳng API thì tài khoản còn mật khẩu tạm vẫn dùng được các chức năng khác.
- **Chưa giới hạn số lần đăng nhập sai.**
- **Đổi mật khẩu / đăng xuất chưa vô hiệu access token ngay:** token cũ còn dùng được tối đa 15 phút (refresh token cũ thì bị hủy ngay).
- **Ảnh tải lên lưu trên ổ đĩa máy chủ:** gói miễn phí của Render xóa ổ đĩa khi deploy lại hoặc khởi động lại, ảnh bị mất.
- **Backend trên host ngủ sau khoảng 15 phút không dùng;** lần mở đầu tiên phải chờ khoảng 50 giây.
- **Chưa có test E2E cho giao diện;** có 39 test tự động cho backend và bộ Postman.
- **Cơ sở dữ liệu chỉ có bảng của bản 1.x** (có `employees`, chưa có `users`, chưa có bảng lịch sử Flyway): backend không tự nâng cấp được, Flyway dừng với lỗi "non-empty schema". Cách xử lý: dùng cơ sở dữ liệu trống (Flyway tự tạo bảng), hoặc xóa bảng `employees` cũ nếu không cần dữ liệu.

## 7. Hướng phát triển (theo thứ tự ưu tiên)

1. **Gộp hồ sơ nhân viên vào tài khoản:** bảng `users` chính là nhân viên, thêm cột mã nhân viên, phòng ban, chức vụ, ngày vào làm; bỏ bảng `employees`. Danh bạ, đơn nghỉ, tổng quan đọc cùng một nguồn; mỗi người chỉ nhập một lần. Cân nhắc mỗi người một vai trò (`users.role_id`) thay cho bảng nối `user_role`, vì thực tế mỗi người chỉ giữ một vai trò.
2. Bảng phòng ban (và chức vụ) thay cho chữ tự do.
3. Chặn ở máy chủ khi tài khoản còn mật khẩu tạm.
4. Quản trị viên đặt lại mật khẩu cho người dùng (cấp mật khẩu tạm mới).
5. Giới hạn số lần đăng nhập sai.
6. Vô hiệu access token ngay khi đổi mật khẩu / đăng xuất mọi nơi.
7. Lưu ảnh ra dịch vụ lưu trữ ngoài (S3, Cloudinary).
8. Test E2E cho các luồng chính.
9. Số ngày phép còn lại theo năm (hiện ngoài phạm vi).
