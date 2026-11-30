-- V3: vai trò USER (nhân viên) chỉ giữ quyền xem danh bạ GET /api/employees.
-- Gỡ các quyền giao diện nhân viên không dùng tới: xem tổng quan, xem công ty, xem chi tiết công ty, xem chi tiết nhân viên.
-- Chỉ gỡ khỏi vai trò USER; các quyền vẫn còn trong danh mục và vẫn thuộc HR / SUPER_ADMIN.
-- Cơ sở dữ liệu mới (chưa có vai trò nào) thì lệnh này không xóa gì; DatabaseSeeder tạo USER với đúng 1 quyền.
DELETE FROM permission_role
WHERE role_id IN (SELECT id FROM roles WHERE name = 'USER')
  AND permission_id IN (
    SELECT id FROM permissions
    WHERE (method = 'GET' AND api_path = '/api/dashboard')
       OR (method = 'GET' AND api_path = '/api/companies')
       OR (method = 'GET' AND api_path = '/api/companies/{id}')
       OR (method = 'GET' AND api_path = '/api/employees/{id}')
  );
