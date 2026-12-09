-- V7: cài đặt hệ thống dạng khóa – giá trị.
-- Dùng đầu tiên cho việc đặt lại mật khẩu quản trị qua biến môi trường ADMIN_RESET_PASSWORD:
-- lưu chuỗi băm (BCrypt) của giá trị đã áp dụng để mỗi giá trị chỉ dùng một lần,
-- máy chủ khởi động lại (ngủ / thức, deploy lại) không đặt lại mật khẩu thêm lần nữa.
CREATE TABLE system_settings (
  setting_key   VARCHAR(100) NOT NULL,
  setting_value VARCHAR(255) NOT NULL,
  updated_at    DATETIME(6)  NOT NULL,
  PRIMARY KEY (setting_key)
) DEFAULT CHARSET = utf8mb4;
