-- V5: M3 Hợp đồng lao động.
-- applied_at: thời điểm lương / phụ cấp / vị trí của hợp đồng đã được chép vào hồ sơ (users).
-- Hợp đồng kích hoạt trước ngày hiệu lực thì chờ tới ngày hiệu lực mới chép (job hằng ngày).
CREATE TABLE contracts (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  created_at      DATETIME(6)  NOT NULL,
  updated_at      DATETIME(6)  NOT NULL,
  contract_no     VARCHAR(30)  NOT NULL,
  user_id         BIGINT       NOT NULL,
  type            ENUM('FIXED_TERM', 'INDEFINITE', 'PROBATION') NOT NULL,
  position_id     BIGINT       DEFAULT NULL,
  start_date      DATE         NOT NULL,
  end_date        DATE         DEFAULT NULL,
  salary          BIGINT       NOT NULL,
  allowance       BIGINT       DEFAULT NULL,
  status          ENUM('ACTIVE', 'DRAFT', 'EXPIRED', 'TERMINATED') NOT NULL,
  signed_date     DATE         DEFAULT NULL,
  terminated_date DATE         DEFAULT NULL,
  note            VARCHAR(500) DEFAULT NULL,
  applied_at      DATETIME(6)  DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_contracts_contract_no UNIQUE (contract_no),
  CONSTRAINT fk_contracts_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT fk_contracts_position FOREIGN KEY (position_id) REFERENCES positions (id)
) DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_contracts_user_status ON contracts (user_id, status);
CREATE INDEX idx_contracts_status_end ON contracts (status, end_date);
