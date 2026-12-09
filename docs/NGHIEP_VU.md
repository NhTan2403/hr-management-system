# Nghiệp vụ, phạm vi và giới hạn

Mô tả các luồng nghiệp vụ của bản 2.4.0, quy tắc hệ thống đang kiểm tra, phạm vi và những giới hạn hiện tại. Chi tiết API ở [API_CONTRACT.md](API_CONTRACT.md), bảng dữ liệu ở [DATABASE.md](DATABASE.md).

## 1. Tác nhân

Mỗi tác nhân ứng với một vai trò tạo sẵn. Quản trị viên có thể tạo thêm vai trò và chỉnh quyền của từng vai trò (luồng L4).

| Tác nhân | Vai trò | Làm được gì |
|:---|:---|:---|
| Nhân viên | `USER` | Đăng nhập, đổi mật khẩu (bắt buộc ở lần đầu); xem hồ sơ của mình, tự sửa thông tin cá nhân, ngân hàng, học vấn, kinh nghiệm, người phụ thuộc, liên hệ khẩn cấp; xem, in hợp đồng của mình; gửi, theo dõi, rút đơn nghỉ của mình; xem danh bạ và sơ đồ tổ chức. Dùng giao diện nhân viên `/` |
| Trưởng phòng | `MANAGER` | Mọi việc của Nhân viên; xem danh sách và hồ sơ nhân viên **trong phòng mình quản lý** (gồm phòng con và cấp dưới trực tiếp), không thấy lương. Vào được giao diện quản trị |
| Phòng nhân sự | `HR` | Mọi việc của Nhân viên; thêm nhân viên kèm tài khoản, sửa hồ sơ, đổi tình trạng làm việc, cấp lại mật khẩu tạm; lập, kích hoạt, chấm dứt, in hợp đồng lao động; quản lý phòng ban, vị trí công việc; xem và duyệt / từ chối đơn nghỉ; xem tổng quan, công ty. Chỉ gán được vai trò `USER`, `MANAGER` |
| Quản trị viên | `SUPER_ADMIN` | Toàn quyền: mọi việc của Phòng nhân sự; xóa tài khoản, gán mọi vai trò; quản lý công ty, vai trò, quyền |

Một người giữ được nhiều vai trò (ví dụ trưởng phòng nhân sự có cả `HR` và `MANAGER`). Ai có ít nhất một quyền quản lý (thêm phòng ban, thêm công ty, xem nhân sự, đơn nghỉ, vai trò hoặc quyền) thì vào được giao diện quản trị; còn lại chỉ dùng giao diện nhân viên ([`AuthContext.jsx`](../frontend/src/auth/AuthContext.jsx)).

## 2. Luồng nghiệp vụ

### L1. Cấp tài khoản và đăng nhập lần đầu

```mermaid
sequenceDiagram
    actor QTV as Phòng nhân sự
    actor NV as Nhân viên
    participant GD as Giao diện
    participant HT as Hệ thống

    QTV->>HT: Thêm nhân viên (hồ sơ, phòng ban, vị trí, email, mật khẩu tạm, vai trò)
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

- Không có tự đăng ký: mọi tài khoản do Phòng nhân sự / quản trị viên tạo khi thêm nhân viên ở trang Hồ sơ nhân sự. Quên mật khẩu thì Phòng nhân sự cấp lại mật khẩu tạm, người nhận lại phải đổi ở lần đăng nhập sau.
- Tài khoản quản trị đầu tiên được tạo tự động ở lần chạy đầu (xem [README](../README.md#đăng-nhập-lần-đầu)) và không bị bắt đổi mật khẩu.
- Code chính: [`user/UserService.java`](../backend/src/main/java/vn/stu/mvp/user/UserService.java) (`create`), [`auth/AuthService.java`](../backend/src/main/java/vn/stu/mvp/auth/AuthService.java) (`login`, `changePassword`), [`auth/Guards.jsx`](../frontend/src/auth/Guards.jsx) (`RequireAuth`), [`auth/FirstPasswordPage.jsx`](../frontend/src/auth/FirstPasswordPage.jsx), [`employee/EmployeeForm.jsx`](../frontend/src/employee/EmployeeForm.jsx).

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

### L3. Quản lý danh mục: phòng ban, vị trí, công ty, tổng quan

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
- **Phòng ban** (Phòng nhân sự): mã, tên, phòng cha (dạng cây), trưởng phòng, công ty. Sơ đồ tổ chức vẽ từ cây này.
- **Vị trí công việc** (Phòng nhân sự): mã, tên, mô tả, khung lương; gắn với một phòng hoặc dùng chung.
- **Công ty** (Quản trị viên): tên, mô tả, địa chỉ, logo.
- **Tổng quan** (Phòng nhân sự, Quản trị viên): số nhân viên đang làm, tài khoản, công ty, phòng ban, vị trí, vai trò, quyền, số đơn chờ duyệt, số nhân viên theo phòng ban.
- Code chính: [`department/`](../backend/src/main/java/vn/stu/mvp/department), [`position/`](../backend/src/main/java/vn/stu/mvp/position), [`company/`](../backend/src/main/java/vn/stu/mvp/company), [`dashboard/DashboardController.java`](../backend/src/main/java/vn/stu/mvp/dashboard/DashboardController.java); giao diện dùng chung [`components/CrudPage.jsx`](../frontend/src/components/CrudPage.jsx).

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

### L6. Hồ sơ nhân sự và vòng đời nhân viên

```mermaid
sequenceDiagram
    actor NS as Phòng nhân sự
    actor TP as Trưởng phòng
    actor NV as Nhân viên
    participant HT as Hệ thống

    NS->>HT: Thêm nhân viên (L1): chọn phòng ban, vị trí, quản lý trực tiếp, lương
    HT->>HT: Công ty lấy theo phòng; kiểm tra vị trí thuộc phòng, lương trong khung (QT-H3 … QT-H6)
    NS->>HT: Bổ sung mục hồ sơ: ngân hàng, học vấn, kinh nghiệm, người phụ thuộc, liên hệ khẩn cấp
    NV->>HT: Tự sửa thông tin cá nhân và các mục hồ sơ của mình
    TP->>HT: Xem hồ sơ nhân viên phòng mình
    HT-->>TP: Hồ sơ không kèm lương; người ngoài phòng bị từ chối (QT-H8)
    NS->>HT: Đổi tình trạng: tạm nghỉ / nghỉ việc (ngày, lý do)
    HT->>HT: Kiểm tra QT-H7, nghỉ việc thì đăng xuất mọi thiết bị
```

Tình trạng làm việc của nhân viên:

```mermaid
stateDiagram-v2
    [*] --> DangLam: Thêm nhân viên
    DangLam --> TamNghi: Tạm nghỉ (thai sản, nghỉ dài ngày…)
    TamNghi --> DangLam: Đi làm lại
    DangLam --> NghiViec: Nghỉ việc (ngày, lý do)
    TamNghi --> NghiViec: Nghỉ việc
    NghiViec --> DangLam: Nhận lại
    DangLam: Đang làm việc (ACTIVE)
    TamNghi: Tạm nghỉ (ON_LEAVE)
    NghiViec: Đã nghỉ việc (RESIGNED)
```

- Người đã nghỉ việc vẫn giữ hồ sơ (lọc "Đã nghỉ việc" để xem), không hiện trong danh bạ, không đăng nhập được cho tới khi được nhận lại (đổi về Đang làm việc).
- Code chính: [`user/UserService.java`](../backend/src/main/java/vn/stu/mvp/user/UserService.java) (`apply`, `changeStatus`), [`security/DataScope.java`](../backend/src/main/java/vn/stu/mvp/security/DataScope.java), [`profile/ProfileItemService.java`](../backend/src/main/java/vn/stu/mvp/profile/ProfileItemService.java), giao diện [`employee/`](../frontend/src/employee), [`auth/ProfilePage.jsx`](../frontend/src/auth/ProfilePage.jsx).

### L7. Hợp đồng lao động

```mermaid
sequenceDiagram
    actor NS as Phòng nhân sự
    actor NV as Nhân viên
    participant HT as Hệ thống

    NS->>HT: Lập hợp đồng nháp (loại, chức danh, thời hạn, lương)
    HT->>HT: Kiểm tra QT-HD1 … QT-HD4
    NS->>HT: In hợp đồng, hai bên ký giấy
    NS->>HT: Kích hoạt (ngày ký)
    HT->>HT: Kiểm tra QT-HD5 (không trùng thời gian với hợp đồng hiệu lực khác)
    alt Đã tới ngày hiệu lực
        HT->>HT: Chép lương, phụ cấp, chức danh vào hồ sơ
    else Chưa tới
        HT->>HT: Job hằng ngày chép đúng ngày hiệu lực
    end
    NV->>HT: Xem, in hợp đồng của mình
    HT->>HT: Job hằng ngày: qua ngày hết hạn → Hết hạn
    opt Chấm dứt sớm / nghỉ việc
        NS->>HT: Chấm dứt (ngày, lý do) hoặc cho nghỉ việc
        HT-->>NS: Hợp đồng Đã chấm dứt
    end
```

```mermaid
stateDiagram-v2
    [*] --> Nhap: Lập hợp đồng
    Nhap --> Nhap: Sửa
    Nhap --> [*]: Xóa nháp
    Nhap --> HieuLuc: Kích hoạt (đã ký)
    HieuLuc --> HetHan: Qua ngày hết hạn (job hằng ngày)
    HieuLuc --> ChamDut: Chấm dứt sớm / nhân viên nghỉ việc
    HetHan --> [*]
    ChamDut --> [*]
    Nhap: Nháp (DRAFT)
    HieuLuc: Đang hiệu lực (ACTIVE)
    HetHan: Hết hạn (EXPIRED)
    ChamDut: Đã chấm dứt (TERMINATED)
```

- Trang hợp đồng có thẻ "Sắp hết hạn" (≤ 30 ngày) và "Chưa có hợp đồng" để Phòng nhân sự gia hạn kịp thời.
- Hợp đồng đã ký không sửa, không xóa; muốn đổi lương / chức danh thì chấm dứt và lập hợp đồng mới (từ module Quyết định nhân sự sẽ có thêm quyết định tăng lương, điều chuyển).
- Code chính: [`contract/ContractService.java`](../backend/src/main/java/vn/stu/mvp/contract/ContractService.java) (`activate`, `terminate`, `runDaily`), [`contract/ContractJob.java`](../backend/src/main/java/vn/stu/mvp/contract/ContractJob.java), giao diện [`contract/`](../frontend/src/contract).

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
| QT-H1 | Mã nhân viên không trùng; email, mã NV, số CCCD, mã số thuế đúng định dạng | `UserCreateRequest`, `UserUpdateRequest`, `UserService.apply` |
| QT-H2 | Nhân viên đủ 15 tuổi; ngày chính thức không trước ngày vào làm | `UserService.apply` |
| QT-H3 | Công ty của nhân viên lấy theo phòng ban; đổi công ty của phòng thì nhân viên chuyển theo | `UserService.apply`, `DepartmentService.update` |
| QT-H4 | Vị trí gắn với một phòng chỉ gán cho nhân viên phòng đó hoặc phòng con | `UserService.apply` |
| QT-H5 | Lương nằm trong khung lương của vị trí | `UserService.apply` |
| QT-H6 | Quản lý trực tiếp không là chính mình, không là người đã nghỉ việc | `UserService.apply` |
| QT-H7 | Nghỉ việc bắt buộc ngày (không trước ngày vào làm) và lý do; không tự cho mình nghỉ; người đang là trưởng phòng không nghỉ việc, không đổi phòng được | `UserService.changeStatus`, `UserService.apply` |
| QT-H8 | Trưởng phòng chỉ xem nhân viên phòng mình (gồm phòng con) và cấp dưới trực tiếp, không thấy lương; danh bạ không có lương, CCCD, địa chỉ | `DataScope`, `UserResponse`, `DirectoryController` |
| QT-H9 | Phòng nhân sự chỉ gán vai trò `USER`, `MANAGER` | `UserService.resolveRoles` |
| QT-HD1 | Số hợp đồng không trùng; bỏ trống thì tự cấp theo năm | `ContractService.apply` |
| QT-HD2 | Thử việc tối đa 180 ngày, có thời hạn tối đa 36 tháng, đều phải có ngày hết hạn sau ngày hiệu lực; không thời hạn thì không có ngày hết hạn | `ContractService.checkDates` |
| QT-HD3 | Chức danh trên hợp đồng hợp với phòng của nhân viên; lương trong khung của chức danh | `ContractService.checkPosition` |
| QT-HD4 | Không lập / kích hoạt hợp đồng cho người đã nghỉ việc; ngày ký không sau hôm nay | `ContractService.apply`, `activate` |
| QT-HD5 | Mỗi người tại một thời điểm tối đa một hợp đồng hiệu lực (thời gian không chồng nhau) | `ContractService.activate` |
| QT-HD6 | Chỉ sửa / xóa hợp đồng Nháp; chỉ chấm dứt hợp đồng đang hiệu lực, ngày chấm dứt không sau ngày hết hạn | `ContractService.update`, `delete`, `terminate` |
| QT-HD7 | Lương, phụ cấp, chức danh trong hồ sơ lấy theo hợp đồng đã áp dụng, không sửa tay | `ContractService.applyToProfile`, `UserService.apply` |
| QT-HD8 | Nghỉ việc thì hợp đồng đang hiệu lực chấm dứt theo ngày nghỉ | `ContractService.endForResignation` |
| QT-O1 | Mã phòng ban, mã vị trí không trùng | `DepartmentService`, `PositionService` |
| QT-O2 | Cây phòng ban không có vòng (phòng cha không là chính nó hoặc phòng con) | `DepartmentService.apply` |
| QT-O3 | Trưởng phòng phải là nhân viên đang làm việc thuộc chính phòng đó | `DepartmentService.apply` |
| QT-O4 | Không xóa phòng còn phòng con hoặc nhân viên; không xóa vị trí còn người giữ | `DepartmentService.delete`, `PositionService.delete` |
| QT-O5 | Lương tối thiểu không lớn hơn lương tối đa | `PositionService.apply` |
| QT-C1 | Xóa công ty không xóa tài khoản, phòng ban; chỉ bỏ liên kết công ty | `CompanyService.delete` |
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
- Hồ sơ nhân sự đầy đủ (công việc, cá nhân, thuế – bảo hiểm, ngân hàng, học vấn, kinh nghiệm, người phụ thuộc, liên hệ khẩn cấp), tình trạng làm việc, danh bạ.
- Hợp đồng lao động: lập, kích hoạt, chấm dứt, tự hết hạn, cảnh báo sắp hết hạn, danh sách chưa có hợp đồng, bản in.
- Cơ cấu tổ chức: phòng ban dạng cây, trưởng phòng, vị trí công việc có khung lương, sơ đồ tổ chức.
- Công ty thành viên.
- Đơn nghỉ phép: gửi, rút, duyệt, từ chối, theo dõi.
- Trang tổng quan số liệu.
- Hai giao diện: nhân viên (`/`) và quản trị (`/admin`), dùng được trên máy tính và điện thoại.

## 5. Ngoài phạm vi

- Tuyển dụng.
- Chấm công.
- Theo dõi số ngày phép còn lại.
- Lương, thuế thu nhập cá nhân, bảo hiểm.
- KPI, đánh giá, đào tạo.

## 6. Giới hạn hiện tại

- **Đổi lương / chức danh giữa kỳ hợp đồng** phải chấm dứt và lập hợp đồng mới; quyết định tăng lương, điều chuyển (phụ lục hợp đồng) làm ở module Quyết định nhân sự.
- **Bản PDF do trình duyệt in ra** từ mẫu chung, chưa có mẫu riêng cho từng công ty.
- **Trưởng phòng chưa duyệt đơn nghỉ của phòng mình;** đơn nghỉ vẫn do Phòng nhân sự duyệt.
- **Bắt đổi mật khẩu lần đầu mới chặn ở giao diện.** Gọi thẳng API thì tài khoản còn mật khẩu tạm vẫn dùng được các chức năng khác.
- **Chưa giới hạn số lần đăng nhập sai.**
- **Đổi mật khẩu / đăng xuất chưa vô hiệu access token ngay:** token cũ còn dùng được tối đa 15 phút (refresh token cũ thì bị hủy ngay).
- **Ảnh tải lên lưu trên ổ đĩa máy chủ:** gói miễn phí của Render xóa ổ đĩa khi deploy lại hoặc khởi động lại, ảnh bị mất.
- **Backend trên host ngủ sau khoảng 15 phút không dùng;** lần mở đầu tiên phải chờ khoảng 50 giây.
- **Chưa có test E2E cho giao diện;** có 58 test tự động cho backend và bộ Postman.
- **Cơ sở dữ liệu chỉ có bảng của bản 1.x** (có `employees`, chưa có `users`, chưa có bảng lịch sử Flyway): backend không tự nâng cấp được, Flyway dừng với lỗi "non-empty schema". Cách xử lý: dùng cơ sở dữ liệu trống (Flyway tự tạo bảng), hoặc xóa bảng `employees` cũ nếu không cần dữ liệu.

## 7. Hướng phát triển (theo thứ tự ưu tiên)

Các module tiếp theo theo `DESIGN_V3.md`: quyết định nhân sự (tăng lương, điều chuyển, bổ nhiệm), nghỉ phép theo số ngày phép còn lại và trưởng phòng duyệt, chấm công, bảng lương, bảo hiểm – thuế, tuyển dụng, đánh giá. Ngoài ra:

1. Chặn ở máy chủ khi tài khoản còn mật khẩu tạm.
2. Giới hạn số lần đăng nhập sai.
3. Vô hiệu access token ngay khi đổi mật khẩu / đăng xuất mọi nơi.
4. Lưu ảnh ra dịch vụ lưu trữ ngoài (S3, Cloudinary).
5. Test E2E cho các luồng chính.
