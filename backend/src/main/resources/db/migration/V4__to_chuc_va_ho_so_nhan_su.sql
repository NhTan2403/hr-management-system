-- V4: M1 Tổ chức + M2 Hồ sơ nhân sự.
-- - Thêm phòng ban (dạng cây, có trưởng phòng), vị trí công việc (khung lương).
-- - Gộp hồ sơ nhân viên (employees) vào tài khoản (users): users thêm các cột công việc, cá nhân, thuế & bảo hiểm, tình trạng.
-- - Thêm 5 bảng con của hồ sơ: tài khoản ngân hàng, học vấn, lịch sử làm việc, người phụ thuộc, liên hệ khẩn cấp.
-- - Chuyển dữ liệu employees sang users rồi bỏ bảng employees và cột users.age.
-- Viết theo cú pháp chung MySQL 8 / TiDB (không dùng CREATE TABLE ... SELECT, mỗi ALTER một thay đổi).

-- ---------- M1: Tổ chức ----------
CREATE TABLE departments (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  created_at  DATETIME(6)  NOT NULL,
  updated_at  DATETIME(6)  NOT NULL,
  code        VARCHAR(20)  NOT NULL,
  name        VARCHAR(100) NOT NULL,
  description VARCHAR(500) DEFAULT NULL,
  parent_id   BIGINT       DEFAULT NULL,
  manager_id  BIGINT       DEFAULT NULL,
  company_id  BIGINT       DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_departments_code UNIQUE (code),
  CONSTRAINT fk_departments_parent FOREIGN KEY (parent_id) REFERENCES departments (id),
  CONSTRAINT fk_departments_manager FOREIGN KEY (manager_id) REFERENCES users (id),
  CONSTRAINT fk_departments_company FOREIGN KEY (company_id) REFERENCES companies (id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE positions (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  created_at    DATETIME(6)  NOT NULL,
  updated_at    DATETIME(6)  NOT NULL,
  code          VARCHAR(20)  NOT NULL,
  name          VARCHAR(100) NOT NULL,
  description   TEXT,
  min_salary    BIGINT       DEFAULT NULL,
  max_salary    BIGINT       DEFAULT NULL,
  department_id BIGINT       DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_positions_code UNIQUE (code),
  CONSTRAINT fk_positions_department FOREIGN KEY (department_id) REFERENCES departments (id)
) DEFAULT CHARSET = utf8mb4;

-- ---------- M2: cột hồ sơ trong users ----------
ALTER TABLE users ADD COLUMN employee_code VARCHAR(20) DEFAULT NULL;
ALTER TABLE users ADD COLUMN department_id BIGINT DEFAULT NULL;
ALTER TABLE users ADD COLUMN position_id BIGINT DEFAULT NULL;
ALTER TABLE users ADD COLUMN manager_id BIGINT DEFAULT NULL;
ALTER TABLE users ADD COLUMN employment_type ENUM('FULL_TIME', 'INTERN', 'PART_TIME', 'PROBATION') DEFAULT NULL;
ALTER TABLE users ADD COLUMN start_date DATE DEFAULT NULL;
ALTER TABLE users ADD COLUMN official_date DATE DEFAULT NULL;
ALTER TABLE users ADD COLUMN base_salary BIGINT DEFAULT NULL;
ALTER TABLE users ADD COLUMN allowance BIGINT DEFAULT NULL;
ALTER TABLE users ADD COLUMN phone VARCHAR(20) DEFAULT NULL;
ALTER TABLE users ADD COLUMN date_of_birth DATE DEFAULT NULL;
ALTER TABLE users ADD COLUMN id_number VARCHAR(20) DEFAULT NULL;
ALTER TABLE users ADD COLUMN id_issue_date DATE DEFAULT NULL;
ALTER TABLE users ADD COLUMN id_issue_place VARCHAR(100) DEFAULT NULL;
ALTER TABLE users ADD COLUMN marital_status ENUM('MARRIED', 'OTHER', 'SINGLE') DEFAULT NULL;
ALTER TABLE users ADD COLUMN tax_code VARCHAR(20) DEFAULT NULL;
ALTER TABLE users ADD COLUMN social_insurance_no VARCHAR(20) DEFAULT NULL;
ALTER TABLE users ADD COLUMN status ENUM('ACTIVE', 'ON_LEAVE', 'RESIGNED') NOT NULL DEFAULT 'ACTIVE';
ALTER TABLE users ADD COLUMN resign_date DATE DEFAULT NULL;
ALTER TABLE users ADD COLUMN resign_reason VARCHAR(500) DEFAULT NULL;

CREATE UNIQUE INDEX uk_users_employee_code ON users (employee_code);
ALTER TABLE users ADD CONSTRAINT fk_users_department FOREIGN KEY (department_id) REFERENCES departments (id);
ALTER TABLE users ADD CONSTRAINT fk_users_position FOREIGN KEY (position_id) REFERENCES positions (id);
ALTER TABLE users ADD CONSTRAINT fk_users_manager FOREIGN KEY (manager_id) REFERENCES users (id);

-- ---------- M2: bảng con của hồ sơ ----------
CREATE TABLE bank_accounts (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  user_id        BIGINT       NOT NULL,
  bank_name      VARCHAR(100) NOT NULL,
  account_number VARCHAR(30)  NOT NULL,
  account_holder VARCHAR(100) DEFAULT NULL,
  branch         VARCHAR(100) DEFAULT NULL,
  is_primary     BOOLEAN      NOT NULL DEFAULT FALSE,
  PRIMARY KEY (id),
  CONSTRAINT fk_bank_accounts_user FOREIGN KEY (user_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE educations (
  id        BIGINT       NOT NULL AUTO_INCREMENT,
  user_id   BIGINT       NOT NULL,
  school    VARCHAR(150) NOT NULL,
  major     VARCHAR(100) DEFAULT NULL,
  degree    VARCHAR(50)  DEFAULT NULL,
  from_year INT          DEFAULT NULL,
  to_year   INT          DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_educations_user FOREIGN KEY (user_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE work_histories (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  user_id      BIGINT       NOT NULL,
  company_name VARCHAR(150) NOT NULL,
  position     VARCHAR(100) DEFAULT NULL,
  from_date    DATE         DEFAULT NULL,
  to_date      DATE         DEFAULT NULL,
  description  VARCHAR(500) DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_work_histories_user FOREIGN KEY (user_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE dependents (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  user_id       BIGINT       NOT NULL,
  full_name     VARCHAR(100) NOT NULL,
  relationship  VARCHAR(50)  NOT NULL,
  date_of_birth DATE         DEFAULT NULL,
  id_number     VARCHAR(20)  DEFAULT NULL,
  tax_deduction BOOLEAN      NOT NULL DEFAULT FALSE,
  PRIMARY KEY (id),
  CONSTRAINT fk_dependents_user FOREIGN KEY (user_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE emergency_contacts (
  id           BIGINT       NOT NULL AUTO_INCREMENT,
  user_id      BIGINT       NOT NULL,
  full_name    VARCHAR(100) NOT NULL,
  relationship VARCHAR(50)  DEFAULT NULL,
  phone        VARCHAR(20)  NOT NULL,
  address      VARCHAR(255) DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_emergency_contacts_user FOREIGN KEY (user_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

-- ---------- Chuyển dữ liệu employees → users ----------
-- 1. Phòng ban, vị trí từ chữ tự do cũ (mỗi giá trị khác nhau thành một dòng, mã tự sinh)
INSERT INTO departments (code, name, created_at, updated_at)
SELECT CONCAT('PB', LPAD(CAST(ROW_NUMBER() OVER (ORDER BY d.department) AS CHAR), 3, '0')), d.department,
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (SELECT DISTINCT TRIM(department) AS department FROM employees WHERE TRIM(department) <> '') d;

INSERT INTO positions (code, name, created_at, updated_at)
SELECT CONCAT('VT', LPAD(CAST(ROW_NUMBER() OVER (ORDER BY p.position) AS CHAR), 3, '0')), p.position,
       CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
FROM (SELECT DISTINCT TRIM(position) AS position FROM employees WHERE position IS NOT NULL AND TRIM(position) <> '') p;

-- 2. Người đã có tài khoản cùng email: ghép hồ sơ vào tài khoản
UPDATE users SET
  employee_code = (SELECT e.employee_code FROM employees e WHERE LOWER(TRIM(e.email)) = users.email ORDER BY e.id LIMIT 1),
  department_id = (SELECT d.id FROM employees e JOIN departments d ON d.name = TRIM(e.department)
                   WHERE LOWER(TRIM(e.email)) = users.email ORDER BY e.id LIMIT 1),
  position_id   = (SELECT p.id FROM employees e JOIN positions p ON p.name = TRIM(e.position)
                   WHERE LOWER(TRIM(e.email)) = users.email ORDER BY e.id LIMIT 1),
  start_date    = (SELECT e.hire_date FROM employees e WHERE LOWER(TRIM(e.email)) = users.email ORDER BY e.id LIMIT 1)
WHERE EXISTS (SELECT 1 FROM employees e WHERE LOWER(TRIM(e.email)) = users.email);

-- 3. Người chưa có tài khoản: tạo tài khoản mới (mỗi email một người), chưa đăng nhập được
--    cho tới khi quản trị viên đặt mật khẩu tạm.
INSERT INTO users (created_at, updated_at, name, email, password, must_change_password, employee_code,
                   department_id, position_id, start_date, status, employment_type)
SELECT CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, e.full_name, LOWER(TRIM(e.email)), '{disabled}', TRUE, e.employee_code,
       (SELECT d.id FROM departments d WHERE d.name = TRIM(e.department)),
       (SELECT p.id FROM positions p WHERE p.name = TRIM(e.position)),
       e.hire_date, 'ACTIVE', 'FULL_TIME'
FROM employees e
WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.email = LOWER(TRIM(e.email)))
  AND e.id = (SELECT MIN(e2.id) FROM employees e2 WHERE LOWER(TRIM(e2.email)) = LOWER(TRIM(e.email)));

INSERT INTO user_role (user_id, role_id)
SELECT u.id, r.id FROM users u, roles r
WHERE r.name = 'USER' AND u.password = '{disabled}'
  AND NOT EXISTS (SELECT 1 FROM user_role ur WHERE ur.user_id = u.id AND ur.role_id = r.id);

-- 4. Bỏ quyền của API /api/employees cũ (hồ sơ nay quản lý qua /api/users, danh bạ qua /api/directory)
DELETE FROM permission_role WHERE permission_id IN (SELECT id FROM permissions WHERE api_path LIKE '/api/employees%');
DELETE FROM permissions WHERE api_path LIKE '/api/employees%';

-- 5. Phòng nhân sự (HR) từ nay tạo và sửa hồ sơ nhân viên, chọn vai trò USER / MANAGER cho nhân viên
INSERT INTO permission_role (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.name = 'HR'
  AND ((p.method = 'POST' AND p.api_path = '/api/users') OR (p.method = 'PUT' AND p.api_path = '/api/users/{id}')
       OR (p.method = 'GET' AND p.api_path = '/api/roles'))
  AND NOT EXISTS (SELECT 1 FROM permission_role pr WHERE pr.role_id = r.id AND pr.permission_id = p.id);

-- 6. Bỏ bảng cũ và cột tuổi (thay bằng ngày sinh)
DROP TABLE employees;
ALTER TABLE users DROP COLUMN age;
