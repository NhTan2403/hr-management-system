-- V10: M8 Khen thưởng & vi phạm.
-- amount: tiền thưởng, hoặc khoản bồi thường thiệt hại khấu trừ vào lương (vi phạm); 0 nếu không có tiền.
-- payroll_month (YYYY-MM): tháng đưa vào kỳ lương; trống khi không có tiền.
CREATE TABLE rewards_disciplines (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  created_at     DATETIME(6)  NOT NULL,
  updated_at     DATETIME(6)  NOT NULL,
  user_id        BIGINT       NOT NULL,
  kind           ENUM('DISCIPLINE', 'REWARD') NOT NULL,
  title          VARCHAR(200) NOT NULL,
  decision_date  DATE         NOT NULL,
  amount         BIGINT       NOT NULL,
  payroll_month  CHAR(7)      DEFAULT NULL,
  description    VARCHAR(1000) DEFAULT NULL,
  created_by     BIGINT       DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_rd_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT fk_rd_created_by FOREIGN KEY (created_by) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_rd_user ON rewards_disciplines (user_id);
CREATE INDEX idx_rd_payroll_month ON rewards_disciplines (payroll_month);
