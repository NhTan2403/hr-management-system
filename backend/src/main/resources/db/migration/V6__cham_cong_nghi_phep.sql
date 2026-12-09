-- V6: M5 Chấm công + M6 Nghỉ phép.
-- Ca làm việc, ngày lễ dùng chung toàn tập đoàn. Tuần làm việc thứ Hai – thứ Sáu.
CREATE TABLE shifts (
  id                 BIGINT       NOT NULL AUTO_INCREMENT,
  created_at         DATETIME(6)  NOT NULL,
  updated_at         DATETIME(6)  NOT NULL,
  code               VARCHAR(20)  NOT NULL,
  name               VARCHAR(100) NOT NULL,
  start_time         TIME         NOT NULL,
  end_time           TIME         NOT NULL,
  break_minutes      INT          NOT NULL,
  late_grace_minutes INT          NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_shifts_code UNIQUE (code)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE holidays (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  holiday_date DATE         NOT NULL,
  name         VARCHAR(100) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_holidays_date UNIQUE (holiday_date)
) DEFAULT CHARSET = utf8mb4;

-- Ca mặc định của nhân viên; để trống thì dùng ca đầu tiên trong danh mục.
ALTER TABLE users ADD COLUMN shift_id BIGINT DEFAULT NULL;
ALTER TABLE users ADD CONSTRAINT fk_users_shift FOREIGN KEY (shift_id) REFERENCES shifts (id);

CREATE TABLE attendances (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  created_at    DATETIME(6)  NOT NULL,
  updated_at    DATETIME(6)  NOT NULL,
  user_id       BIGINT       NOT NULL,
  work_date     DATE         NOT NULL,
  shift_id      BIGINT       DEFAULT NULL,
  check_in      DATETIME(6)  DEFAULT NULL,
  check_out     DATETIME(6)  DEFAULT NULL,
  late_minutes  INT          NOT NULL,
  early_minutes INT          NOT NULL,
  work_value    DECIMAL(3,2) NOT NULL,
  note          VARCHAR(255) DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_attendances_user_date UNIQUE (user_id, work_date),
  CONSTRAINT fk_attendances_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT fk_attendances_shift FOREIGN KEY (shift_id) REFERENCES shifts (id)
) DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_attendances_date ON attendances (work_date);

-- Quỹ phép năm: mỗi người mỗi năm một dòng. Còn lại = entitled_days − used_days.
CREATE TABLE leave_balances (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  created_at    DATETIME(6)  NOT NULL,
  updated_at    DATETIME(6)  NOT NULL,
  user_id       BIGINT       NOT NULL,
  year          INT          NOT NULL,
  entitled_days DECIMAL(4,1) NOT NULL,
  used_days     DECIMAL(4,1) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_leave_balances_user_year UNIQUE (user_id, year),
  CONSTRAINT fk_leave_balances_user FOREIGN KEY (user_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

-- Số ngày làm việc của đơn (không tính thứ Bảy, Chủ nhật, ngày lễ).
-- Đơn cũ để trống, backend tính bù lúc khởi động.
ALTER TABLE leave_requests ADD COLUMN working_days DECIMAL(4,1) DEFAULT NULL;
CREATE INDEX idx_leave_requests_user_dates ON leave_requests (user_id, start_date, end_date);

-- Trưởng phòng được xem và duyệt đơn nghỉ của phòng mình (cơ sở dữ liệu đang chạy đã có các quyền này
-- từ trước nên bộ khởi tạo không tự cấp thêm). Cơ sở dữ liệu mới chưa có vai trò thì câu lệnh không làm gì.
INSERT INTO permission_role (role_id, permission_id)
SELECT r.id, p.id FROM roles r JOIN permissions p ON 1 = 1
WHERE r.name = 'MANAGER'
  AND ((p.method = 'GET' AND p.api_path IN ('/api/leaves', '/api/leaves/{id}'))
       OR (p.method = 'PUT' AND p.api_path = '/api/leaves/{id}/*'))
  AND NOT EXISTS (SELECT 1 FROM permission_role pr WHERE pr.role_id = r.id AND pr.permission_id = p.id);
