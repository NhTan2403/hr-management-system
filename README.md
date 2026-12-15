# Hệ Thống Quản Lý Nhân Sự

Ứng dụng web quản lý nhân sự nội bộ: cơ cấu tổ chức, hồ sơ nhân sự, hợp đồng, chấm công, nghỉ phép, tài khoản và phân quyền theo vai trò.

## Hai giao diện

- **Giao diện nhân viên** (`/`): trang chủ, chấm công (vào / ra ca), nghỉ phép (quỹ phép, gửi / rút đơn, lịch nghỉ của phòng), phiếu lương, danh bạ, sơ đồ tổ chức, hồ sơ của tôi.
- **Giao diện quản trị** (`/admin`, cho SUPER_ADMIN, HR, MANAGER): tổng quan, báo cáo, hồ sơ nhân sự, hợp đồng, quyết định nhân sự, kỳ lương, khen thưởng & vi phạm, tài sản cấp phát, nội quy & thông báo, bảng công, duyệt nghỉ phép, quỹ phép năm, ca làm việc, ngày lễ, phòng ban, vị trí công việc, công ty, vai trò, quyền.

Đăng nhập xong hệ thống tự đưa vào đúng giao diện theo quyền của tài khoản.

## Chức năng

- **Đăng nhập** bằng JWT; tự gia hạn phiên; đổi mật khẩu. Không có tự đăng ký: Phòng nhân sự tạo tài khoản khi thêm nhân viên, cấp lại mật khẩu tạm khi cần.
- **Tổ chức**: phòng ban dạng cây có trưởng phòng, vị trí công việc có khung lương, sơ đồ tổ chức.
- **Hợp đồng lao động**: thử việc / có thời hạn / không thời hạn, kích hoạt, chấm dứt, tự hết hạn, cảnh báo sắp hết hạn, bản in; lương và chức danh trong hồ sơ lấy theo hợp đồng.
- **Khen thưởng & vi phạm**: ghi vào hồ sơ; thưởng cộng vào lương, khấu trừ bồi thường sau thuế (tối đa 30% theo Bộ luật Lao động).
- **Tài sản cấp phát**: danh mục tài sản, cấp và thu hồi (ghi tình trạng), lịch sử; còn giữ tài sản thì chưa cho nghỉ việc.
- **Nội quy, chính sách, thông báo**: đăng ngay / hẹn giờ, ghim; nhân viên xem bảng tin, xác nhận đã đọc nội quy; Phòng nhân sự xem ai chưa đọc.
- **Báo cáo**: chi phí lương theo tháng / nhóm, cơ cấu nhân sự, biến động vào – nghỉ, hợp đồng sắp hết hạn, tỷ lệ đi trễ; có biểu đồ và xuất Excel.
- **Lương**: kỳ lương tháng tính từ bảng công và hồ sơ; bảo hiểm, thuế TNCN theo quy định 2026 (thông số trong cấu hình); chốt kỳ, xuất Excel; nhân viên xem phiếu lương.
- **Quyết định nhân sự**: bổ nhiệm, tăng lương, điều chuyển, giáng chức; nhân viên / Trưởng phòng đề xuất, Phòng nhân sự duyệt, tới ngày hiệu lực hồ sơ tự cập nhật; quá trình công tác và biểu đồ lương.
- **Hồ sơ nhân sự**: thông tin công việc, cá nhân, thuế – bảo hiểm, ngân hàng, học vấn, kinh nghiệm, người phụ thuộc, liên hệ khẩn cấp; tình trạng làm việc (đang làm, tạm nghỉ, nghỉ việc). Trưởng phòng chỉ xem nhân viên phòng mình.
- **Nghỉ phép**: nhân viên gửi đơn (phép năm, ốm, không lương), số ngày chỉ tính ngày làm việc; quỹ phép năm theo thâm niên; Trưởng phòng duyệt đơn phòng mình, Phòng nhân sự duyệt mọi đơn; lịch nghỉ.
- **Chấm công**: vào / ra ca trên web theo ca làm việc, tự tính trễ / sớm / công; bảng công tháng, sửa công có lý do, xuất Excel; danh mục ca và ngày lễ.
- **Công ty**: thêm, sửa, xóa, tìm kiếm; tải ảnh đại diện và logo.
- **Vai trò và Quyền**: phân quyền động — quản trị viên gán quyền cho vai trò ngay trên giao diện, có hiệu lực tức thì.
- **Tổng quan**: số liệu tổng và số nhân viên theo phòng ban.

## Công nghệ

- **Frontend**: React 19 (Vite) + Tailwind CSS 4 + React Router — thư mục `frontend/`
- **Backend**: Java 17 + Spring Boot 4 + Spring Security (REST API) — thư mục `backend/`
- **Database**: MySQL, cấu trúc bảng quản lý bằng Flyway (`backend/src/main/resources/db/migration/`)
- **CI/CD**: GitHub Actions (`.github/workflows/deploy.yml`) — push lên `main` là tự deploy

## Bản chạy trên host

- Giao diện (Vercel): https://hr-management-system-ten-virid.vercel.app
- API (Render): https://hr-management-system-api-jres.onrender.com/api/version
- Cơ sở dữ liệu: TiDB Cloud Starter (tương thích MySQL, dùng driver MySQL); trên máy cá nhân chạy MySQL 8.4 bằng Docker

Backend chạy gói miễn phí của Render nên sẽ ngủ sau khoảng 15 phút không dùng; lần mở đầu tiên có thể chờ gần 1 phút.

## Quy trình CI/CD

Mỗi lần push lên `main`:

1. GitHub Actions chạy test backend và build frontend.
2. Render (Auto-Deploy: After CI Checks Pass) chờ workflow trên chạy xanh rồi mới deploy backend; test hỏng thì không deploy. Nếu đặt secret `RENDER_DEPLOY_HOOK` thì workflow gọi thẳng Deploy Hook.
3. Frontend được deploy lên Vercel (qua kết nối GitHub của Vercel; nếu đặt `VERCEL_TOKEN` thì workflow tự deploy bằng Vercel CLI).

Tài liệu: [Nghiệp vụ, phạm vi, giới hạn](docs/NGHIEP_VU.md) · [Thiết kế bản 3.0](docs/DESIGN_V3.md) · [API contract](docs/API_CONTRACT.md) · [Database](docs/DATABASE.md) · [Danh sách trang](docs/PAGES.md) · [Tiến độ và quyết định](docs/PROGRESS.md) · [Hướng dẫn đọc code](docs/HUONG_DAN_DOC_CODE.md)

## Chạy trên máy

Cần Java 17, Node (≥ 20), Docker đang chạy.

### Cách nhanh: một lệnh

```bash
cp .env.local.example .env.local   # rồi điền ADMIN_PASSWORD, SAMPLE_PASSWORD (mật khẩu tự chọn, 8–72 ký tự)
./start.sh                         # MySQL → backend kèm dữ liệu mẫu → giao diện
```

Script bật MySQL bằng Docker, tạo cơ sở dữ liệu `hr_local`, chạy backend (cổng 8080) với dữ liệu mẫu và giao diện (cổng 5173), rồi in địa chỉ và tài khoản đăng nhập. Lần đầu mất vài phút (tải thư viện Maven, `npm install`, thêm dữ liệu mẫu). Cổng đang bận thì script dừng và báo; chạy với cổng khác:

```bash
BACKEND_PORT=8088 FRONTEND_PORT=5177 ./start.sh
```

Dừng bằng Ctrl+C (MySQL vẫn chạy; tắt bằng `docker compose down`). Log ở `logs/backend.log`, `logs/frontend.log`. Chạy lại lần sau không thêm trùng dữ liệu mẫu.

### Từng bước

```bash
docker compose up -d                  # MySQL ở cổng 3307
cd backend && ./mvnw spring-boot:run  # API ở http://localhost:8080
cd frontend && npm install && npm run dev   # Giao diện ở http://localhost:5173
```

Chạy test backend: `cd backend && ./mvnw test` (dùng H2 trong bộ nhớ, không cần MySQL).

Khi backend khởi động, Flyway tự tạo bảng (cơ sở dữ liệu trống) hoặc chạy các file migration mới. Đổi cấu trúc bảng: thêm file `V<số>__<mô_tả>.sql`, không sửa file đã chạy.

Thử API bằng Swagger UI: http://localhost:8080/swagger-ui.html

### Đăng nhập lần đầu

Lần chạy đầu tiên, backend tự tạo 4 vai trò (`SUPER_ADMIN`, `HR`, `MANAGER`, `USER`), danh mục quyền và **một tài khoản quản trị**:

- Email: `admin@example.com` (đổi bằng biến `ADMIN_EMAIL`).
- Mật khẩu: lấy từ biến `ADMIN_PASSWORD`. Nếu không đặt, backend sinh mật khẩu tạm ngẫu nhiên và in **một lần** ra log, ở dòng bắt đầu bằng `Đã tạo tài khoản quản trị`. Đăng nhập xong hãy đổi mật khẩu ở trang Hồ sơ.

### Không còn đăng nhập được tài khoản quản trị

Tài khoản quản trị đầu tiên chỉ được tạo khi bảng `users` còn trống, nên một cơ sở dữ liệu đã có người dùng (ví dụ nâng cấp từ bản cũ) có thể không có tài khoản quản trị nào dùng được. Cách lấy lại:

1. Đặt biến môi trường `ADMIN_EMAIL` (email tài khoản quản trị) và `ADMIN_RESET_PASSWORD` (mật khẩu tạm, 8–72 ký tự), rồi khởi động lại / deploy lại backend.
2. Lúc khởi động, nếu đã có tài khoản email đó: đặt mật khẩu mới, thêm vai trò `SUPER_ADMIN`, đưa về trạng thái đang làm việc, đăng xuất mọi phiên cũ. Nếu chưa có: tạo tài khoản `SUPER_ADMIN`. Cả hai trường hợp đều phải đổi mật khẩu ở lần đăng nhập đầu. Log ghi một dòng `... bằng ADMIN_RESET_PASSWORD` kèm email (không ghi mật khẩu); giá trị sai (quá ngắn / dài, email sai) chỉ ghi lỗi vào log, ứng dụng vẫn chạy.
3. Đăng nhập, đổi mật khẩu, rồi **xóa biến `ADMIN_RESET_PASSWORD`**.

Mỗi giá trị `ADMIN_RESET_PASSWORD` chỉ áp dụng **một lần** (backend lưu chuỗi băm của giá trị đã dùng trong bảng `system_settings`): nếu quên xóa biến, máy chủ khởi động lại (deploy, ngủ rồi thức trên gói miễn phí) sẽ không đặt lại mật khẩu bạn vừa đổi, chỉ ghi nhắc xóa biến vào log. Muốn đặt lại lần nữa thì dùng một giá trị khác.

Tài khoản nhân viên do Phòng nhân sự / quản trị viên tạo khi thêm nhân viên ở trang **Hồ sơ nhân sự** (`/admin/employees`) với mật khẩu tạm; người được cấp phải đổi mật khẩu ở lần đăng nhập đầu. Hệ thống không có chức năng tự đăng ký.

Tài khoản quản trị đầu tiên chỉ được tạo khi bảng `users` còn trống. Muốn có sẵn dữ liệu mẫu (2 công ty, 10 phòng ban, 11 vị trí, 27 nhân viên đủ hồ sơ) để thử giao diện, đặt thêm mật khẩu chung cho các tài khoản mẫu (email dạng `ten.ho@saomai.vn`, ví dụ `maianh.tran@saomai.vn` là trưởng phòng nhân sự):

```bash
cd backend && SEED_SAMPLE_DATA=true SAMPLE_PASSWORD='<mật khẩu tự chọn>' ./mvnw spring-boot:run
```

## Biến môi trường khi deploy

| Nơi | Biến | Ý nghĩa |
|:---|:---|:---|
| Backend | `DB_URL` | `jdbc:mysql://<host>:<port>/<db>?createDatabaseIfNotExist=true&sslMode=VERIFY_IDENTITY` |
| Backend | `DB_USER`, `DB_PASSWORD` | Tài khoản MySQL |
| Backend | `FRONTEND_URL` | Địa chỉ frontend được phép gọi API (CORS), nhiều địa chỉ cách nhau bằng dấu phẩy |
| Backend | `ADMIN_EMAIL`, `ADMIN_PASSWORD` | Tài khoản quản trị đầu tiên (xem "Đăng nhập lần đầu") |
| Backend | `ADMIN_RESET_PASSWORD` | Chỉ đặt khi cần lấy lại tài khoản quản trị `ADMIN_EMAIL` (xem "Không còn đăng nhập được tài khoản quản trị"); xóa sau khi đăng nhập |
| Backend | `JWT_SECRET` | Khóa ký token, ít nhất 32 ký tự ngẫu nhiên. **Nên đặt:** không đặt thì mỗi lần khởi động sinh khóa mới, mọi người bị đăng xuất sau mỗi lần deploy hoặc máy chủ ngủ rồi thức |
| Backend | `PAYROLL_PERSONAL_DEDUCTION`, `PAYROLL_DEPENDENT_DEDUCTION`, `PAYROLL_INSURANCE_RATE`, `PAYROLL_EMPLOYER_INSURANCE_RATE`, `PAYROLL_INSURANCE_SALARY_CAP`, `PAYROLL_TAX_BRACKETS`, `PAYROLL_FLAT_TAX_RATE`, `PAYROLL_FLAT_TAX_THRESHOLD` | Thông số tính lương; không đặt thì dùng mức năm 2026 (xem `application.yml`) |
| Backend | `UPLOAD_DIR` | Thư mục ảnh cũ (trước 2.12.0, ảnh nay lưu trong cơ sở dữ liệu), mặc định `./uploads` |
| Backend | `SEED_SAMPLE_DATA` | `true` để thêm dữ liệu mẫu (chỉ thêm một lần) |
| Backend | `SAMPLE_PASSWORD` | Mật khẩu chung của tài khoản mẫu; không đặt thì tài khoản mẫu chưa đăng nhập được |
| Frontend | `VITE_API_URL` | Địa chỉ backend |

Ảnh tải lên (ảnh đại diện, logo) lưu trong cơ sở dữ liệu từ bản 2.12.0, nên không mất khi Render deploy lại.

## Secrets trên GitHub (Settings → Secrets and variables → Actions)

| Secret | Lấy ở đâu |
|:---|:---|
| `RENDER_DEPLOY_HOOK` | Render → service → Settings → Deploy Hook |
| `VERCEL_TOKEN` | Vercel → Account Settings → Tokens |
| `VERCEL_ORG_ID`, `VERCEL_PROJECT_ID` | Vercel → Project → Settings |
