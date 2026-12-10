# Hệ Thống Quản Lý Nhân Sự

Monorepo: `backend/` (Java 17, Spring Boot 4, Spring Security + JWT, JPA, MySQL) và `frontend/` (React 19, Vite, Tailwind CSS 4, React Router 7, Axios).

## Đọc trước khi sửa

- `docs/API_CONTRACT.md` — giao kèo FE ↔ BE. **Đổi API: sửa contract → backend → frontend.**
- `docs/DATABASE.md` — bảng và quan hệ.
- `docs/PAGES.md` — danh sách trang, cấu trúc thư mục frontend.
- `docs/PROGRESS.md` — tiến độ, hạn chế đã biết, nhật ký quyết định. Cập nhật khi xong một tính năng.

## Lệnh

```bash
docker compose up -d                          # MySQL cổng 3307
cd backend && ./mvnw spring-boot:run          # API cổng 8080
cd backend && ./mvnw test                     # toàn bộ test (H2, không cần MySQL)
cd frontend && npm run dev                    # giao diện cổng 5173
cd frontend && npm run lint && npm run build
```

## Quy ước backend

- Mỗi tính năng một package dưới `vn.stu.mvp`: `user` (hồ sơ nhân sự kèm tài khoản), `department`, `position`, `profile`, `directory`, `company`, `role`, `permission`, `leave` (đơn nghỉ, quỹ phép), `attendance` (ca, ngày lễ, chấm công), `contract`, `decision` (quyết định nhân sự), `payroll` (kỳ lương, phiếu lương), `reward` (khen thưởng & vi phạm), `report` (báo cáo), `announcement` (nội quy, thông báo), `asset` (tài sản cấp phát), `auth`, `dashboard`, `file`; dùng chung ở `common`, `security`, `seed`.
- Trong mỗi package: `X` (entity), `XRepository`, `XRequest` / `XResponse` (record), `XService`, `XController`. Tham khảo `company/` làm mẫu.
- Controller không trả entity: luôn qua record `XResponse.from(entity)`. Không bao giờ đưa `password` vào response.
- Quan hệ luôn `FetchType.LAZY`. Service đánh dấu `@Transactional`.
- Lỗi nghiệp vụ ném `NotFoundException` (404), `ConflictException` (409), `BadRequestException` (400), `UnauthorizedException` (401); `GlobalExceptionHandler` đổi thành `{"message": "..."}`. Thông báo viết bằng tiếng Việt, nói rõ người dùng cần làm gì.
- Danh sách trả `PageResponse<T>`; trường được phép sắp xếp khai báo trong `SORTABLE` của service và kiểm tra bằng `Sorts.only`.
- API mới mặc định cần quyền: thêm quyền tương ứng vào `seed/PermissionCatalog.java` (kèm vai trò được cấp sẵn). Chỉ thêm vào danh sách `PUBLIC` / `AUTHENTICATED` trong `SecurityConfig` khi thật sự cần.
- Mỗi tính năng có test API trong `src/test` kế thừa `ApiTestSupport` (đăng nhập thật, gọi qua MockMvc).

## Quy ước frontend

- Mỗi tính năng một thư mục trong `src/`; component dùng chung ở `src/components/`. **Dùng component dùng chung, không tự tạo Button/Table/Modal mới.**
- Trang quản lý dùng `components/CrudPage.jsx`; tham khảo `department/DepartmentPage.jsx`.
- Gọi API qua `http` trong `config/api.js` (tự gắn token, tự đổi token khi 401). Hiển thị lỗi bằng `errorMessage(e)` và `fieldErrors(e)`.
- Kiểm tra quyền bằng `useAuth().can(method, path)` để ẩn/hiện nút và menu.
- Mọi trang có đủ trạng thái đang tải / lỗi / trống.
- Màu chủ đạo dùng token `brand-*` khai báo ở `src/index.css`; màu trung tính dùng `slate-*`; lỗi dùng `red-*`. Không dùng inline style cho màu sắc.
- Toàn bộ chữ trên giao diện là tiếng Việt.

## Lưu ý

- Push lên `main` sẽ tự deploy lên Render + Vercel (xem `.github/workflows/deploy.yml`).
- Không đưa mật khẩu, khóa bí mật vào mã nguồn; dùng biến môi trường (xem README).
