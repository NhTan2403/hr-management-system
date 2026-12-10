-- V12: M11 Tài sản cấp phát.
-- assets.status: AVAILABLE (trong kho), ASSIGNED (đang cấp), BROKEN (hỏng), LOST (mất).
-- asset_assignments: mỗi lần cấp một dòng; returned_date trống = đang giữ. Mỗi tài sản tối đa một dòng chưa thu hồi (kiểm tra ở ứng dụng).
CREATE TABLE assets (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  created_at     DATETIME(6)  NOT NULL,
  updated_at     DATETIME(6)  NOT NULL,
  code           VARCHAR(30)  NOT NULL,
  name           VARCHAR(150) NOT NULL,
  category       VARCHAR(50)  NOT NULL,
  serial_no      VARCHAR(100) DEFAULT NULL,
  purchase_date  DATE         DEFAULT NULL,
  purchase_value BIGINT       NOT NULL DEFAULT 0,
  status         ENUM('ASSIGNED', 'AVAILABLE', 'BROKEN', 'LOST') NOT NULL,
  note           VARCHAR(500) DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_asset_code UNIQUE (code)
) DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_asset_status ON assets (status);

CREATE TABLE asset_assignments (
  id                BIGINT       NOT NULL AUTO_INCREMENT,
  created_at        DATETIME(6)  NOT NULL,
  updated_at        DATETIME(6)  NOT NULL,
  asset_id          BIGINT       NOT NULL,
  user_id           BIGINT       NOT NULL,
  assigned_date     DATE         NOT NULL,
  returned_date     DATE         DEFAULT NULL,
  return_condition  ENUM('BROKEN', 'GOOD', 'LOST') DEFAULT NULL,
  note              VARCHAR(500) DEFAULT NULL,
  assigned_by       BIGINT       DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_aa_asset FOREIGN KEY (asset_id) REFERENCES assets (id),
  CONSTRAINT fk_aa_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT fk_aa_assigned_by FOREIGN KEY (assigned_by) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_aa_asset ON asset_assignments (asset_id);
CREATE INDEX idx_aa_user ON asset_assignments (user_id);
