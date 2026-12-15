# Nghiệp vụ, phạm vi và giới hạn

Mô tả các luồng nghiệp vụ của bản 2.8.0, quy tắc hệ thống đang kiểm tra, phạm vi và những giới hạn hiện tại. Chi tiết API ở [API_CONTRACT.md](API_CONTRACT.md), bảng dữ liệu ở [DATABASE.md](DATABASE.md).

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
    actor DS as Người duyệt (Trưởng phòng / Phòng nhân sự)
    participant HT as Hệ thống

    NV->>HT: Xem quỹ phép (được cấp, đã nghỉ, đang chờ, còn có thể xin)
    NV->>HT: Chọn ngày nghỉ
    HT-->>NV: Số ngày làm việc của đơn (bỏ thứ Bảy, Chủ nhật, ngày lễ), cảnh báo nếu vượt quỹ
    NV->>HT: Gửi đơn (loại nghỉ, từ ngày, đến ngày, lý do)
    HT->>HT: Kiểm tra quy tắc QT-N1 … QT-N4, QT-N8 … QT-N10
    alt Vi phạm quy tắc
        HT-->>NV: Báo lỗi, không lưu
    else Hợp lệ
        HT-->>NV: Đơn ở trạng thái Chờ duyệt
    end
    opt Nhân viên đổi ý (khi còn Chờ duyệt)
        NV->>HT: Rút đơn
        HT-->>NV: Đơn bị xóa
    end
    DS->>HT: Xem đơn trong phạm vi (Trưởng phòng: phòng mình), lọc trạng thái / loại / phòng ban, xem lịch nghỉ
    DS->>HT: Duyệt (ghi chú không bắt buộc) hoặc Từ chối (bắt buộc lý do)
    HT->>HT: Kiểm tra QT-N6, QT-N7, QT-N11, QT-N12; ghi người duyệt và thời điểm
    opt Duyệt đơn phép năm
        HT->>HT: Tính lại số ngày đã dùng trong quỹ phép
    end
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

- Loại nghỉ: phép năm (`ANNUAL`), ốm (`SICK`), không lương (`UNPAID`). Số ngày của đơn chỉ tính ngày làm việc; chỉ phép năm trừ vào quỹ phép.
- Quỹ phép năm: 12 ngày + 1 ngày mỗi đủ 5 năm thâm niên (tính tới 1/1); người vào làm trong năm tính theo số tháng còn lại (làm tròn 0,5 ngày); thực tập sinh không có phép năm. Tạo tự động đầu năm và khi nhân viên mới vào làm; Phòng nhân sự sửa được số ngày được cấp (ví dụ phép thưởng), không sửa được số đã nghỉ.
- Đơn vắt qua năm mới trừ vào quỹ của từng năm theo số ngày làm việc của năm đó.
- Nhân viên nghỉ việc: đơn còn chờ duyệt tự bị từ chối.
- Đơn đã duyệt hoặc bị từ chối là trạng thái cuối, không xử lý lại.
- Code chính: [`leave/LeaveService.java`](../backend/src/main/java/vn/stu/mvp/leave/LeaveService.java) (`create`, `cancel`, `review`), [`leave/LeaveBalanceService.java`](../backend/src/main/java/vn/stu/mvp/leave/LeaveBalanceService.java), [`leave/LeavePolicy.java`](../backend/src/main/java/vn/stu/mvp/leave/LeavePolicy.java), [`leave/LeaveJob.java`](../backend/src/main/java/vn/stu/mvp/leave/LeaveJob.java), giao diện [`leave/`](../frontend/src/leave).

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

### L8. Chấm công

```mermaid
sequenceDiagram
    actor NV as Nhân viên
    actor NS as Phòng nhân sự
    actor TP as Trưởng phòng
    participant HT as Hệ thống

    NV->>HT: Mở trang Chấm công
    HT-->>NV: Ca của mình, trạng thái hôm nay, công tháng
    NV->>HT: Vào ca
    HT->>HT: Kiểm tra QT-CC1 … QT-CC3, tính phút trễ
    NV->>HT: Ra ca (bấm lại được, lấy giờ mới nhất)
    HT->>HT: Tính phút về sớm và công của ngày (QT-CC4)
    TP->>HT: Xem bảng công tháng của phòng mình
    NS->>HT: Xem bảng công toàn công ty, xuất Excel
    NS->>HT: Thêm / sửa công một ngày kèm lý do (quên chấm, công tác…)
    HT->>HT: Kiểm tra QT-CC5, QT-CC6, tính lại trễ / sớm / công
```

- Phòng nhân sự khai báo ca làm việc (giờ bắt đầu, kết thúc, nghỉ giữa ca, số phút cho phép trễ) và ngày lễ (kể cả nghỉ bù). Mỗi nhân viên có một ca mặc định; để trống thì theo ca đầu tiên trong danh mục.
- Bảng công tháng: công chuẩn = số ngày làm việc trong tháng; công tính lương = công chấm + ngày nghỉ phép năm đã duyệt; thống kê lần / phút đi trễ, về sớm, quên ra ca, vắng không phép. Dữ liệu này là đầu vào cho kỳ lương (module Lương).
- Code chính: [`attendance/AttendanceService.java`](../backend/src/main/java/vn/stu/mvp/attendance/AttendanceService.java), [`attendance/AttendanceCalc.java`](../backend/src/main/java/vn/stu/mvp/attendance/AttendanceCalc.java), [`attendance/WorkCalendar.java`](../backend/src/main/java/vn/stu/mvp/attendance/WorkCalendar.java), giao diện [`attendance/`](../frontend/src/attendance).

### L9. Quyết định nhân sự (bổ nhiệm, tăng lương, điều chuyển, giáng chức)

```mermaid
sequenceDiagram
    actor DX as Người đề xuất (nhân viên cho mình / Trưởng phòng cho phòng mình / Phòng nhân sự)
    actor NS as Phòng nhân sự
    participant HT as Hệ thống

    DX->>HT: Lập đề xuất (loại, phòng / vị trí / lương mới, ngày hiệu lực, lý do)
    HT->>HT: Chụp phòng ban, vị trí, lương hiện tại; kiểm tra QT-QĐ1 … QT-QĐ6
    HT-->>DX: Đề xuất Chờ duyệt
    opt Người lập đổi ý
        DX->>HT: Rút đề xuất
    end
    NS->>HT: Duyệt (cấp số quyết định) hoặc Từ chối (bắt buộc lý do)
    HT->>HT: Kiểm tra lại theo hồ sơ hiện tại, QT-QĐ7
    alt Ngày hiệu lực ≤ hôm nay
        HT->>HT: Áp dụng ngay vào hồ sơ
    else Ngày hiệu lực sau hôm nay
        HT->>HT: Job hằng ngày áp dụng khi tới ngày
    end
    HT-->>DX: Quyết định Đã áp dụng; hồ sơ, biểu đồ lương cập nhật
```

```mermaid
stateDiagram-v2
    [*] --> ChoDuyet: Lập đề xuất hợp lệ
    ChoDuyet --> [*]: Người lập rút
    ChoDuyet --> TuChoi: Phòng nhân sự từ chối / nhân viên nghỉ việc
    ChoDuyet --> DaDuyet: Duyệt, ngày hiệu lực sau hôm nay
    ChoDuyet --> DaApDung: Duyệt, ngày hiệu lực ≤ hôm nay
    DaDuyet --> DaApDung: Tới ngày hiệu lực (job)
    DaDuyet --> TuChoi: Nhân viên nghỉ việc trước ngày hiệu lực
    ChoDuyet: Chờ duyệt (PENDING)
    DaDuyet: Đã duyệt, chờ hiệu lực (APPROVED)
    DaApDung: Đã áp dụng (APPLIED)
    TuChoi: Từ chối (REJECTED)
```

- Hợp đồng và quyết định cùng là nguồn của lương, vị trí trong hồ sơ: giá trị hiện hành là của hợp đồng đang hiệu lực hoặc quyết định đã áp dụng gần nhất. Đổi lương / vị trí giữa kỳ hợp đồng dùng quyết định, không cần lập hợp đồng mới.
- Trưởng phòng không thấy lương hiện tại của nhân viên (đề xuất tăng lương vẫn nhập lương mới; hệ thống kiểm tra mức tăng).
- Code chính: [`decision/DecisionService.java`](../backend/src/main/java/vn/stu/mvp/decision/DecisionService.java) (`create`, `approve`, `reject`, `runDaily`, `salaryHistory`), [`decision/DecisionJob.java`](../backend/src/main/java/vn/stu/mvp/decision/DecisionJob.java), giao diện [`decision/`](../frontend/src/decision).

### L10. Kỳ lương

```mermaid
sequenceDiagram
    actor NS as Phòng nhân sự
    actor NV as Nhân viên
    participant HT as Hệ thống

    NS->>HT: Sửa xong bảng công tháng, tạo kỳ lương tháng
    HT->>HT: Lấy lương, phụ cấp, người phụ thuộc từ hồ sơ; công thực từ bảng công; thông số từ cấu hình
    HT-->>NS: Phiếu lương nháp từng người, tổng chi phí
    opt Có sai sót (thiếu công, đổi lương…)
        NS->>HT: Sửa bảng công / hồ sơ rồi Tính lại
    end
    NS->>HT: Chốt kỳ (sau ngày cuối tháng)
    HT-->>NS: Kỳ đã chốt: không sửa, không tính lại
    NV->>HT: Xem phiếu lương của mình
    HT-->>NV: Phiếu các kỳ đã chốt, giải thích từng dòng
```

- **Công:** công chuẩn = số ngày làm việc trong tháng (thứ Hai – thứ Sáu, đã trừ ngày lễ); công thực = công chấm + ngày nghỉ phép năm đã duyệt, không vượt công chuẩn. Ngày lễ đã nằm sẵn trong lương tháng nên không cộng vào công thực (Điều 112 Bộ luật Lao động 2019: nghỉ lễ hưởng nguyên lương; cách quy đổi do quy chế lương của doanh nghiệp).
- **Lương theo công** = lương × công thực ÷ công chuẩn. **Tổng thu nhập** = lương theo công + phụ cấp (+ khoản bù bảo hiểm); thu nhập trong kỳ = tổng + thưởng (khen thưởng có tiền của tháng, M8).
- **Bảo hiểm người lao động** = 10,5% (BHXH 8%, BHYT 1,5%, BHTN 1%) × min(lương, mức trần 46.800.000đ = 20 lần lương cơ sở). Chỉ người có hợp đồng lao động (toàn thời gian, bán thời gian); tháng có từ 14 ngày làm việc không hưởng lương trở lên (vào làm / nghỉ việc giữa tháng, nghỉ không lương, vắng) thì không đóng.
- **Thử việc (hợp đồng thử việc riêng), thực tập:** không thuộc diện đóng bảo hiểm bắt buộc; được trả thêm khoản bằng phần bảo hiểm công ty phải đóng (21,5%) tính trên lương theo công (Điều 168 Bộ luật Lao động 2019).
- **Thuế TNCN** (hợp đồng lao động): thu nhập tính thuế = thu nhập − bảo hiểm − 15.500.000 − 6.200.000 × số người phụ thuộc đăng ký giảm trừ (không âm), áp biểu lũy tiến từng phần 5 bậc theo tháng: đến 10 triệu 5%; trên 10 đến 30 triệu 10%; trên 30 đến 60 triệu 20%; trên 60 đến 100 triệu 30%; trên 100 triệu 35%. Thử việc / thực tập: khấu trừ 10% trên thu nhập khi từ 5.000.000đ trở lên.
- **Khấu trừ bồi thường thiệt hại** (vi phạm có tiền, M8): luật cấm phạt tiền thay kỷ luật (Điều 127 Bộ luật Lao động 2019); chỉ khấu trừ bồi thường, trừ sau thuế (không giảm thu nhập tính thuế), mỗi tháng tối đa 30% tiền lương thực trả sau bảo hiểm và thuế (Điều 102, 129).
- **Thực lĩnh** = thu nhập − bảo hiểm − thuế − khấu trừ. Người nghỉ việc giữa tháng vẫn có phiếu lương theo công đã làm.
- **Nguồn:** Nghị quyết 110/2025/UBTVQH15 (giảm trừ gia cảnh, áp dụng từ kỳ tính thuế 2026); Luật Thuế thu nhập cá nhân số 109/2025/QH15 (Điều 9 biểu thuế 5 bậc, Điều 10 giảm trừ; thu nhập từ tiền lương áp dụng từ kỳ tính thuế 2026); Luật Bảo hiểm xã hội 2024, Nghị định 158/2025/NĐ-CP (đối tượng đóng, quy tắc 14 ngày); Bộ luật Lao động 2019 (Điều 48, 112, 168). Tổng hợp từ bài viết của thuvienphapluat.vn, Báo Chính phủ, Tuổi Trẻ, KPMG — **cần đối chiếu văn bản gốc** trước khi dùng thật, nhất là mức trần lương đóng bảo hiểm và ngưỡng khấu trừ 10%.
- Mọi thông số trên nằm trong `application.yml` (`app.payroll.*`, đổi bằng biến môi trường `PAYROLL_*`), không viết cứng trong code; mỗi kỳ lương lưu lại thông số đã dùng.

- Code chính: [`payroll/PayrollCalculator.java`](../backend/src/main/java/vn/stu/mvp/payroll/PayrollCalculator.java) (công thức, ví dụ tính tay ở `PayrollCalculatorTest`), [`payroll/TaxTable.java`](../backend/src/main/java/vn/stu/mvp/payroll/TaxTable.java), [`payroll/PayrollService.java`](../backend/src/main/java/vn/stu/mvp/payroll/PayrollService.java), giao diện [`payroll/`](../frontend/src/payroll).

### L11. Khen thưởng & vi phạm

- Phòng nhân sự ghi khen thưởng / vi phạm vào hồ sơ (nội dung, ngày quyết định, số tiền nếu có, tháng đưa vào lương). Nhân viên xem của mình ở trang "Của tôi".
- Thưởng có tiền cộng vào thu nhập tháng lương đã chọn (tính thuế). Vi phạm có tiền là **bồi thường thiệt hại khấu trừ vào lương**, không phải phạt tiền: trừ sau thuế, tối đa 30% tiền lương thực trả của tháng (Điều 102, 127, 129 Bộ luật Lao động 2019).
- Kỳ lương của tháng đó còn nháp thì bấm **Tính lại** để cập nhật; kỳ đã chốt không đổi và khóa các khoản thuộc tháng đó.
- Code chính: [`reward/RewardService.java`](../backend/src/main/java/vn/stu/mvp/reward/RewardService.java), [`reward/RewardPayrollAdjustments.java`](../backend/src/main/java/vn/stu/mvp/reward/RewardPayrollAdjustments.java), giao diện [`reward/`](../frontend/src/reward).

### L12. Báo cáo

- Phòng nhân sự xem 5 báo cáo, mỗi báo cáo xuất được Excel: **chi phí lương** theo tháng (từ các kỳ lương của năm; chi phí = tổng thu nhập + bảo hiểm phần công ty đóng) và theo phòng ban / công ty / loại nhân sự; **cơ cấu nhân sự** đang làm việc theo phòng ban, công ty, loại, giới tính, độ tuổi; **biến động** vào mới / nghỉ việc từng tháng và tỷ lệ nghỉ việc năm; **hợp đồng sắp hết hạn** trong 30 / 60 / 90 ngày, có hay chưa có bản nháp gia hạn; **đi trễ** theo phòng ban và người trễ nhiều nhất trong tháng.
- Chỉ tính nhân viên, không tính tài khoản hệ thống. Nhóm của chi phí lương lấy theo hồ sơ hiện tại của người nhận.
- Code chính: [`report/ReportService.java`](../backend/src/main/java/vn/stu/mvp/report/ReportService.java), giao diện [`report/`](../frontend/src/report).

### L13. Nội quy, chính sách, thông báo

- Phòng nhân sự soạn bài (nội quy lao động, chính sách, thông báo), chọn đăng ngay, hẹn giờ hoặc lưu nháp; gỡ bài về nháp; ghim bài lên đầu bảng tin.
- Mọi người xem bài đã công bố ở trang chủ và trang Bảng tin. Thông báo mở ra là tính đã đọc; nội quy, chính sách phải bấm **"Tôi đã đọc và hiểu"**. Phòng nhân sự xem ai đã đọc, ai chưa trong số nhân viên đang làm việc.
- Nội quy, chính sách phải ghi ngày có hiệu lực. Sửa tiêu đề / nội dung của nội quy, chính sách đã công bố thì các xác nhận cũ bị xóa, mọi người xác nhận lại bản mới.
- Cơ sở: Bộ luật Lao động 2019 — người sử dụng lao động phải thông báo nội quy lao động đến người lao động (Điều 118); nơi sử dụng từ 10 người lao động trở lên phải có nội quy bằng văn bản và đăng ký với cơ quan quản lý lao động (Điều 119), hiệu lực theo Điều 121 (cần đối chiếu văn bản gốc). Hệ thống chỉ hỗ trợ phần thông báo và ghi nhận đã đọc, không thay thủ tục đăng ký.
- Code chính: [`announcement/AnnouncementService.java`](../backend/src/main/java/vn/stu/mvp/announcement/AnnouncementService.java), giao diện [`announcement/`](../frontend/src/announcement).

### L14. Tài sản cấp phát

- Phòng nhân sự lập danh mục tài sản (mã, tên, loại, serial, ngày mua, nguyên giá), cấp cho nhân viên đang làm việc, thu hồi và xem lịch sử từng tài sản. Nhân viên xem tài sản mình đang giữ ở trang "Của tôi".
- Chỉ cấp tài sản đang trong kho; cấp thì chuyển "Đang cấp". Khi thu hồi ghi tình trạng: tốt thì về kho, hỏng, hoặc mất. Tài sản hỏng sửa xong thì chuyển lại "Trong kho".
- Nhân viên còn giữ tài sản thì chưa cho nghỉ việc được (phải bàn giao trước). Hỏng / mất do lỗi người lao động thì Phòng nhân sự ghi khoản bồi thường ở Khen thưởng & vi phạm (khấu trừ vào lương, tối đa 30% mỗi tháng — Điều 129 Bộ luật Lao động 2019).
- Code chính: [`asset/AssetService.java`](../backend/src/main/java/vn/stu/mvp/asset/AssetService.java), giao diện [`asset/`](../frontend/src/asset).

## 3. Quy tắc nghiệp vụ đang được kiểm tra

| Mã | Quy tắc | Nơi kiểm tra |
|:--:|:---|:---|
| QT-T1 | Email đăng nhập không trùng; lưu chữ thường; không đổi sau khi tạo | `UserService.create` |
| QT-T2 | Tài khoản mới không chọn vai trò thì nhận vai trò `USER` | `UserService.create` |
| QT-T3 | Tài khoản do quản trị viên tạo phải đổi mật khẩu tạm ở lần đăng nhập đầu | Cờ `must_change_password`: đặt ở `UserService.create`, tắt ở `AuthService.changePassword`; chặn ở `Guards.jsx` (`RequireAuth`) và ở máy chủ (`security/MustChangePasswordFilter`: API khác trả 403 `MUST_CHANGE_PASSWORD`) |
| QT-T4 | Sai email / mật khẩu 5 lần trong 15 phút thì khóa đăng nhập email đó 15 phút (429, báo còn bao lâu); email không tồn tại cũng vậy | `auth/LoginAttempts`, `AuthService.login` |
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
| QT-QĐ1 | Bổ nhiệm phải đổi vị trí; tăng lương chỉ đổi lương và lương mới cao hơn; điều chuyển phải đổi phòng ban; giáng chức có lương mới thấp hơn | `DecisionService.validate` |
| QT-QĐ2 | Vị trí sau quyết định dùng chung hoặc thuộc phòng sau quyết định (kể cả phòng cha); lương trong khung vị trí | `DecisionService.validate` |
| QT-QĐ3 | Người đang là trưởng phòng không điều chuyển được | `DecisionService.validate` |
| QT-QĐ4 | Ngày hiệu lực không trước ngày vào làm, không trước quyết định đã áp dụng gần nhất, tối đa một năm tới | `DecisionService.validate` |
| QT-QĐ5 | Mỗi người tối đa một đề xuất chờ duyệt cho mỗi loại; không lập cho người đã nghỉ việc | `DecisionService.create` |
| QT-QĐ6 | Nhân viên chỉ đề xuất cho mình; Trưởng phòng cho nhân viên phòng mình; chỉ người lập rút được đề xuất còn chờ | `DecisionService.create`, `withdraw` |
| QT-QĐ7 | Không tự duyệt / từ chối quyết định về mình; từ chối phải có lý do; duyệt thì cấp số không trùng và kiểm tra lại theo hồ sơ hiện tại | `DecisionService.approve`, `reject`, `nextNumber` |
| QT-QĐ8 | Nghỉ việc thì hủy đề xuất chờ và quyết định chưa tới ngày hiệu lực | `DecisionService.cancelOnResign` |
| QT-QĐ9 | Không xóa phòng ban / vị trí đã có trong quyết định (vị trí: cả hợp đồng); không xóa tài khoản đã lập quyết định cho người khác | `DepartmentService.delete`, `PositionService.delete`, `UserService.delete` |
| QT-L1 | Mỗi tháng một kỳ lương; không lập kỳ cho tháng chưa tới; mỗi người mỗi kỳ một phiếu | `PayrollService.create`; UNIQUE (`year`, `month`), (`period_id`, `user_id`) |
| QT-L2 | Chỉ tính lại / xóa kỳ còn nháp; chỉ chốt sau ngày cuối tháng và khi đã có phiếu; kỳ đã chốt không đổi | `PayrollService.recalculate`, `delete`, `lock` |
| QT-L3 | Công thực = công chấm + phép năm, không vượt công chuẩn (đã trừ ngày lễ) | `PayrollCalculator.compute`, `AttendanceService.monthTotals` |
| QT-L4 | Bảo hiểm 10,5% trên lương (tối đa mức trần) cho người có hợp đồng lao động; tháng từ 14 ngày không hưởng lương không đóng; thử việc / thực tập không đóng, được trả thêm phần công ty đóng | `PayrollCalculator.compute` |
| QT-L5 | Thuế lũy tiến 5 bậc sau giảm trừ (không âm); thử việc / thực tập khấu trừ 10% từ 5 triệu | `TaxTable.tax`, `PayrollCalculator.compute` |
| QT-L6 | Thông số thuế, bảo hiểm đọc từ cấu hình, kiểm tra khi khởi động, lưu vào kỳ | `PayrollSettings`, `PayrollPeriod.useSettings` |
| QT-L7 | Nhân viên chỉ thấy phiếu lương của mình ở kỳ đã chốt; người đã có phiếu lương không xóa tài khoản được | `PayrollService.mine`, `UserService.delete` |
| QT-K1 | Số tiền ≥ 0; có tiền phải chọn tháng lương, không trước tháng quyết định; ngày quyết định không sau hôm nay; không ghi mới cho người đã nghỉ việc | `RewardService.apply` |
| QT-K2 | Không thêm / sửa / xóa khoản thuộc tháng lương đã chốt | `RewardService.checkNotLocked` |
| QT-K3 | Khấu trừ bồi thường trừ sau thuế, tối đa 30% lương thực trả sau bảo hiểm và thuế | `PayrollCalculator.compute` |
| QT-TB1 | Nội quy, chính sách phải có ngày hiệu lực | `AnnouncementService.apply` |
| QT-TB2 | Nhân viên chỉ xem, xác nhận bài đã công bố (nháp, hẹn giờ → 404); mỗi người một lượt đọc | `AnnouncementService.publishedOne`, `markRead` |
| QT-TB3 | Sửa tiêu đề / nội dung nội quy, chính sách đã công bố thì xóa xác nhận cũ | `AnnouncementService.update` |
| QT-TS1 | Mã tài sản không trùng; tình trạng "Đang cấp" chỉ do cấp phát đặt, không đổi tình trạng khi đang cấp | `AssetService.apply` |
| QT-TS2 | Chỉ cấp tài sản trong kho cho người đang làm việc; ngày cấp không sau hôm nay, không trước ngày mua, ngày vào làm, lần thu hồi gần nhất | `AssetService.assign` |
| QT-TS3 | Thu hồi: ngày không trước ngày cấp, không sau hôm nay; tình trạng tốt / hỏng / mất quyết định tình trạng tài sản | `AssetService.giveBack` |
| QT-TS4 | Còn giữ tài sản thì không cho nghỉ việc, không xóa tài khoản; tài sản đã có lịch sử không xóa | `UserService.changeStatus`, `UserService.delete`, `AssetService.delete` |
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
| QT-N8 | Số ngày của đơn chỉ tính ngày làm việc; khoảng ngày chỉ có thứ Bảy, Chủ nhật, ngày lễ thì không gửi được | `LeaveService.create`, `WorkCalendar` |
| QT-N9 | Đơn phép năm không vượt số ngày còn có thể xin (còn lại trừ đơn đang chờ), tính riêng từng năm | `LeaveService.checkAvailable` |
| QT-N10 | Thực tập sinh không có phép năm | `LeavePolicy.entitlement` |
| QT-N11 | Trưởng phòng chỉ xem / duyệt đơn của nhân viên phòng mình (gồm phòng con) và cấp dưới trực tiếp | `LeaveService.spec`, `DataScope.canSee` |
| QT-N12 | Từ chối phải có lý do; duyệt đơn phép năm khi quỹ còn đủ, duyệt xong trừ quỹ | `LeaveService.review`, `LeaveBalanceService.recomputeUsed` |
| QT-N13 | Số ngày phép được cấp là bội số 0,5, không nhỏ hơn số đã dùng + đang chờ; không tự sửa quỹ phép của mình | `LeaveBalanceService.update` |
| QT-N14 | Nghỉ việc thì đơn còn chờ duyệt tự bị từ chối | `LeaveService.rejectPendingOnResign` |
| QT-CC1 | Chỉ chấm công ngày làm việc; không chấm khi đang tạm nghỉ hoặc có đơn nghỉ đã duyệt hôm đó | `AttendanceService.offReason` |
| QT-CC2 | Mỗi người mỗi ngày một dòng: vào ca một lần; ra ca phải sau vào ca | `AttendanceService.checkIn`, `checkOut`; UNIQUE (`user_id`, `work_date`) |
| QT-CC3 | Không vào ca sau giờ kết thúc ca | `AttendanceService.checkIn` |
| QT-CC4 | Trễ = giờ vào − (bắt đầu ca + cho phép trễ); sớm = kết thúc ca − giờ ra; công 1 / 0,5 (trễ + sớm ≥ nửa thời gian làm việc) / 0 (thiếu giờ vào hoặc ra) | `AttendanceCalc.compute` |
| QT-CC5 | Thêm / sửa công phải ghi lý do; không cho ngày chưa tới, cuối tuần, ngày lễ, ngoài thời gian làm việc, ngày có đơn nghỉ | `AttendanceService.create`, `update`, `checkEditableDay` |
| QT-CC6 | Phòng nhân sự không tự sửa công của chính mình | `AttendanceService.create`, `update` |
| QT-CC7 | Ca kết thúc sau khi bắt đầu, nghỉ giữa ca ngắn hơn ca; không xóa ca đang gán hoặc đã có chấm công; mã ca, ngày lễ không trùng | `ShiftService`, `HolidayService` |
| QT-F1 | Ảnh chỉ nhận jpg, jpeg, png, gif, webp; tối đa 5 MB; thư mục `avatars` hoặc `logos` | `FileStorageService.store` |

Danh sách có phân trang chỉ cho sắp xếp theo các trường khai báo sẵn (`SORTABLE` trong từng service); trường khác bị từ chối.

## 4. Phạm vi

- Tài khoản: quản trị viên cấp, đổi mật khẩu lần đầu, đăng nhập / đăng xuất, hồ sơ cá nhân, ảnh đại diện.
- Phân quyền theo vai trò, cấu hình trên giao diện, có hiệu lực ngay.
- Hồ sơ nhân sự đầy đủ (công việc, cá nhân, thuế – bảo hiểm, ngân hàng, học vấn, kinh nghiệm, người phụ thuộc, liên hệ khẩn cấp), tình trạng làm việc, danh bạ.
- Hợp đồng lao động: lập, kích hoạt, chấm dứt, tự hết hạn, cảnh báo sắp hết hạn, danh sách chưa có hợp đồng, bản in.
- Khen thưởng & vi phạm: ghi vào hồ sơ, đưa thưởng / khấu trừ bồi thường vào kỳ lương.
- Lương: kỳ lương tháng từ bảng công và hồ sơ, bảo hiểm, thuế TNCN theo quy định 2026, chốt kỳ, phiếu lương của tôi, xuất Excel.
- Quyết định nhân sự: bổ nhiệm, tăng lương, điều chuyển, giáng chức; đề xuất – duyệt – tự áp dụng theo ngày hiệu lực; quá trình công tác và biểu đồ lương trên hồ sơ.
- Cơ cấu tổ chức: phòng ban dạng cây, trưởng phòng, vị trí công việc có khung lương, sơ đồ tổ chức.
- Công ty thành viên.
- Nghỉ phép: gửi, rút, duyệt (Trưởng phòng theo phòng, Phòng nhân sự toàn bộ), từ chối có lý do; quỹ phép năm theo thâm niên; lịch nghỉ.
- Chấm công trên web theo ca; ca làm việc, ngày lễ; bảng công tháng, sửa công có lý do, xuất Excel.
- Trang tổng quan số liệu.
- Hai giao diện: nhân viên (`/`) và quản trị (`/admin`), dùng được trên máy tính và điện thoại.

## 5. Ngoài phạm vi

- Tuyển dụng.
- Chấm công bằng máy vân tay / khuôn mặt, GPS, ca qua nửa đêm, làm thêm giờ.
- Nghỉ nửa ngày (đơn tính theo ngày nguyên); chuyển phép năm cũ sang năm sau tự động (Phòng nhân sự cộng tay vào số ngày được cấp).
- Quyết toán thuế năm, báo cáo nộp cơ quan thuế / bảo hiểm, phần bảo hiểm công ty đóng trên phiếu lương.
- KPI, đánh giá, đào tạo.

## 6. Giới hạn hiện tại

- **Quyết định không sinh văn bản / phụ lục hợp đồng để in;** chỉ ghi nhận và cập nhật hồ sơ.
- **Bản PDF do trình duyệt in ra** từ mẫu chung, chưa có mẫu riêng cho từng công ty.
- **Thêm / xóa ngày lễ không tính lại đơn nghỉ đã gửi;** đơn giữ số ngày làm việc tính lúc gửi.
- **Người đang tạm nghỉ không bị tính vắng cả tháng** vì chưa lưu ngày bắt đầu tạm nghỉ.
- **Ngày lễ năm sau phải nhập tay** theo thông báo của Nhà nước (Tết âm lịch đổi ngày mỗi năm).
- **Khóa đăng nhập sai lưu trong bộ nhớ máy chủ:** khởi động lại thì bộ đếm về 0; người khác biết email có thể cố tình nhập sai để khóa tài khoản đó 15 phút.
- **Đổi mật khẩu / đăng xuất chưa vô hiệu access token ngay:** token cũ còn dùng được tối đa 15 phút (refresh token cũ thì bị hủy ngay).
- **Ảnh tải lên lưu trên ổ đĩa máy chủ:** gói miễn phí của Render xóa ổ đĩa khi deploy lại hoặc khởi động lại, ảnh bị mất.
- **Backend trên host ngủ sau khoảng 15 phút không dùng;** lần mở đầu tiên phải chờ khoảng 50 giây.
- **Chưa có test E2E cho giao diện;** có 113 test tự động cho backend và bộ Postman.
- **Cơ sở dữ liệu chỉ có bảng của bản 1.x** (có `employees`, chưa có `users`, chưa có bảng lịch sử Flyway): backend không tự nâng cấp được, Flyway dừng với lỗi "non-empty schema". Cách xử lý: dùng cơ sở dữ liệu trống (Flyway tự tạo bảng), hoặc xóa bảng `employees` cũ nếu không cần dữ liệu.

## 7. Hướng phát triển (theo thứ tự ưu tiên)

Các module tiếp theo theo `DESIGN_V3.md`: bảo hiểm – thuế, tuyển dụng, đánh giá. Ngoài ra:

1. Vô hiệu access token ngay khi đổi mật khẩu / đăng xuất mọi nơi.
2. Lưu ảnh bền vững (trong cơ sở dữ liệu hoặc dịch vụ lưu trữ ngoài).
3. Test E2E cho các luồng chính.
