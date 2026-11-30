-- V1: cấu trúc cơ sở dữ liệu của bản 2.1.0 (9 bảng).
-- Sinh từ chính các entity JPA (Hibernate tạo trên MySQL 8 trống rồi xuất ra), giữ nguyên
-- tên khóa ngoại / unique để khớp với cơ sở dữ liệu đã tạo trước đây bằng ddl-auto=update.
-- Cơ sở dữ liệu cũ (đã có bảng) không chạy file này: Flyway đánh dấu baseline ở version 1.
-- Viết theo cú pháp chung MySQL 8 / TiDB.

CREATE TABLE companies (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  created_at  DATETIME(6)  NOT NULL,
  updated_at  DATETIME(6)  NOT NULL,
  address     VARCHAR(255) DEFAULT NULL,
  description TEXT,
  logo        VARCHAR(255) DEFAULT NULL,
  name        VARCHAR(255) NOT NULL,
  PRIMARY KEY (id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE employees (
  id            BIGINT       NOT NULL AUTO_INCREMENT,
  department    VARCHAR(100) NOT NULL,
  email         VARCHAR(100) NOT NULL,
  employee_code VARCHAR(20)  NOT NULL,
  full_name     VARCHAR(100) NOT NULL,
  hire_date     DATE         DEFAULT NULL,
  position      VARCHAR(100) DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT UKetqhw9qqnad1kyjq3ks1glw8x UNIQUE (employee_code)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE permissions (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  created_at DATETIME(6)  NOT NULL,
  updated_at DATETIME(6)  NOT NULL,
  api_path   VARCHAR(255) NOT NULL,
  method     VARCHAR(10)  NOT NULL,
  module     VARCHAR(100) NOT NULL,
  name       VARCHAR(100) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_permissions_path_method UNIQUE (api_path, method)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE roles (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  created_at  DATETIME(6)  NOT NULL,
  updated_at  DATETIME(6)  NOT NULL,
  description VARCHAR(255) DEFAULT NULL,
  name        VARCHAR(100) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT UKofx66keruapi6vyqpv6f2or37 UNIQUE (name)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE users (
  id         BIGINT       NOT NULL AUTO_INCREMENT,
  created_at DATETIME(6)  NOT NULL,
  updated_at DATETIME(6)  NOT NULL,
  address    VARCHAR(255) DEFAULT NULL,
  age        INT          DEFAULT NULL,
  avatar     VARCHAR(255) DEFAULT NULL,
  email      VARCHAR(255) NOT NULL,
  gender     ENUM('FEMALE', 'MALE', 'OTHER') DEFAULT NULL,
  name       VARCHAR(100) NOT NULL,
  password   VARCHAR(255) NOT NULL,
  company_id BIGINT       DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT UK6dotkott2kjsp8vw4d0m25fb7 UNIQUE (email),
  CONSTRAINT FKin8gn4o1hpiwe6qe4ey7ykwq7 FOREIGN KEY (company_id) REFERENCES companies (id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE permission_role (
  role_id       BIGINT NOT NULL,
  permission_id BIGINT NOT NULL,
  PRIMARY KEY (role_id, permission_id),
  CONSTRAINT FK3vhflqw0lwbwn49xqoivrtugt FOREIGN KEY (role_id) REFERENCES roles (id),
  CONSTRAINT FK6mg4g9rc8u87l0yavf8kjut05 FOREIGN KEY (permission_id) REFERENCES permissions (id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE user_role (
  user_id BIGINT NOT NULL,
  role_id BIGINT NOT NULL,
  PRIMARY KEY (user_id, role_id),
  CONSTRAINT FKj345gk1bovqvfame88rcx7yyx FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT FKt7e7djp752sqn6w22i6ocqy6q FOREIGN KEY (role_id) REFERENCES roles (id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE refresh_tokens (
  id         BIGINT      NOT NULL AUTO_INCREMENT,
  created_at DATETIME(6) NOT NULL,
  expires_at DATETIME(6) NOT NULL,
  token_hash VARCHAR(64) NOT NULL,
  user_id    BIGINT      NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT UKo2mlirhldriil2y7krapq4frt UNIQUE (token_hash),
  CONSTRAINT FK1lih5y2npsf8u5o3vhdb9y0os FOREIGN KEY (user_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_refresh_tokens_expires ON refresh_tokens (expires_at);

CREATE TABLE leave_requests (
  id          BIGINT       NOT NULL AUTO_INCREMENT,
  created_at  DATETIME(6)  NOT NULL,
  updated_at  DATETIME(6)  NOT NULL,
  end_date    DATE         NOT NULL,
  reason      VARCHAR(500) NOT NULL,
  review_note VARCHAR(255) DEFAULT NULL,
  reviewed_at DATETIME(6)  DEFAULT NULL,
  start_date  DATE         NOT NULL,
  status      ENUM('APPROVED', 'PENDING', 'REJECTED') NOT NULL,
  type        ENUM('ANNUAL', 'SICK', 'UNPAID') NOT NULL,
  reviewed_by BIGINT       DEFAULT NULL,
  user_id     BIGINT       NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT FKh6s8bo5d59oy52b6nxfguf4yx FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT FKm6br6lc65loui2q8s547hqyv7 FOREIGN KEY (reviewed_by) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;
