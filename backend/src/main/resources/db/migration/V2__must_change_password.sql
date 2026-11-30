-- V2: bắt đổi mật khẩu ở lần đăng nhập đầu.
-- Tài khoản do quản trị viên tạo có must_change_password = TRUE; người dùng đổi mật khẩu xong thì về FALSE.
-- Tài khoản đã có từ trước nhận giá trị mặc định FALSE (không bị bắt đổi).
ALTER TABLE users ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;
