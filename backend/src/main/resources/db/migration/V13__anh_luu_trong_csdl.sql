-- V13: lưu ảnh tải lên (ảnh đại diện, logo) trong cơ sở dữ liệu thay vì ổ đĩa máy chủ
-- (ổ đĩa của host bị xóa mỗi lần deploy / khởi động lại). Ảnh đã được trình duyệt thu nhỏ, tối đa 1 MB.
CREATE TABLE stored_files (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  created_at    DATETIME(6)  NOT NULL,
  folder        VARCHAR(20)  NOT NULL,
  file_name     VARCHAR(150) NOT NULL,
  content_type  VARCHAR(50)  NOT NULL,
  size_bytes    INT          NOT NULL,
  file_data     MEDIUMBLOB   NOT NULL,
  PRIMARY KEY (id)
) DEFAULT CHARSET = utf8mb4;
