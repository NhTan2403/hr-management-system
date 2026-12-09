-- V8: M4 Phát triển sự nghiệp — quyết định nhân sự (bổ nhiệm, tăng lương, điều chuyển, giáng chức).
-- old_*: chụp phòng ban, vị trí, lương lúc lập đề xuất; new_*: giá trị mới (trống = giữ nguyên).
-- decision_no cấp khi duyệt. applied_at: lúc giá trị mới đã chép vào hồ sơ (users).
CREATE TABLE career_decisions (
  id                BIGINT       NOT NULL AUTO_INCREMENT,
  created_at        DATETIME(6)  NOT NULL,
  updated_at        DATETIME(6)  NOT NULL,
  decision_no       VARCHAR(30)  DEFAULT NULL,
  user_id           BIGINT       NOT NULL,
  type              ENUM('APPOINTMENT', 'DEMOTION', 'SALARY_INCREASE', 'TRANSFER') NOT NULL,
  old_department_id BIGINT       DEFAULT NULL,
  new_department_id BIGINT       DEFAULT NULL,
  old_position_id   BIGINT       DEFAULT NULL,
  new_position_id   BIGINT       DEFAULT NULL,
  old_salary        BIGINT       DEFAULT NULL,
  new_salary        BIGINT       DEFAULT NULL,
  effective_date    DATE         NOT NULL,
  reason            VARCHAR(500) NOT NULL,
  status            ENUM('APPLIED', 'APPROVED', 'PENDING', 'REJECTED') NOT NULL,
  proposed_by       BIGINT       NOT NULL,
  reviewed_by       BIGINT       DEFAULT NULL,
  reviewed_at       DATETIME(6)  DEFAULT NULL,
  review_note       VARCHAR(255) DEFAULT NULL,
  applied_at        DATETIME(6)  DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_career_decisions_no UNIQUE (decision_no),
  CONSTRAINT fk_cd_user FOREIGN KEY (user_id) REFERENCES users (id),
  CONSTRAINT fk_cd_old_department FOREIGN KEY (old_department_id) REFERENCES departments (id),
  CONSTRAINT fk_cd_new_department FOREIGN KEY (new_department_id) REFERENCES departments (id),
  CONSTRAINT fk_cd_old_position FOREIGN KEY (old_position_id) REFERENCES positions (id),
  CONSTRAINT fk_cd_new_position FOREIGN KEY (new_position_id) REFERENCES positions (id),
  CONSTRAINT fk_cd_proposed_by FOREIGN KEY (proposed_by) REFERENCES users (id),
  CONSTRAINT fk_cd_reviewed_by FOREIGN KEY (reviewed_by) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_cd_user_status ON career_decisions (user_id, status);
CREATE INDEX idx_cd_status_effective ON career_decisions (status, effective_date);
