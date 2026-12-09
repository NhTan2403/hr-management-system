-- V9: M7 Lương — kỳ lương tháng và phiếu lương.
-- Kỳ lương lưu lại thông số đã dùng khi tính (giảm trừ, tỷ lệ và mức trần bảo hiểm, biểu thuế, thuế suất khấu trừ)
-- để kỳ đã chốt không đổi khi cấu hình thay đổi theo luật mới.
-- payslips.insurance_allowance: người không thuộc diện đóng bảo hiểm bắt buộc (thử việc, thực tập) được trả thêm
-- khoản tương đương mức bảo hiểm phần người sử dụng lao động đóng. tax_method: lũy tiến (hợp đồng lao động)
-- hoặc khấu trừ cố định (thử việc, thực tập).
CREATE TABLE payroll_periods (
  id                  BIGINT       NOT NULL AUTO_INCREMENT,
  created_at          DATETIME(6)  NOT NULL,
  updated_at          DATETIME(6)  NOT NULL,
  year                INT          NOT NULL,
  month               INT          NOT NULL,
  standard_days       DECIMAL(4,1) NOT NULL,
  status              ENUM('DRAFT', 'LOCKED') NOT NULL,
  locked_by           BIGINT       DEFAULT NULL,
  locked_at           DATETIME(6)  DEFAULT NULL,
  calculated_at       DATETIME(6)  DEFAULT NULL,
  personal_deduction  BIGINT       NOT NULL,
  dependent_deduction BIGINT       NOT NULL,
  insurance_rate      DECIMAL(6,4) NOT NULL,
  employer_insurance_rate DECIMAL(6,4) NOT NULL,
  insurance_salary_cap BIGINT      NOT NULL,
  tax_brackets        VARCHAR(255) NOT NULL,
  flat_tax_rate       DECIMAL(6,4) NOT NULL,
  flat_tax_threshold  BIGINT       NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_payroll_periods_year_month UNIQUE (year, month),
  CONSTRAINT fk_payroll_periods_locked_by FOREIGN KEY (locked_by) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

CREATE TABLE payslips (
  id                  BIGINT       NOT NULL AUTO_INCREMENT,
  created_at          DATETIME(6)  NOT NULL,
  updated_at          DATETIME(6)  NOT NULL,
  period_id           BIGINT       NOT NULL,
  user_id             BIGINT       NOT NULL,
  base_salary         BIGINT       NOT NULL,
  allowance           BIGINT       NOT NULL,
  standard_days       DECIMAL(4,1) NOT NULL,
  actual_days         DECIMAL(4,1) NOT NULL,
  insurance_allowance BIGINT       NOT NULL,
  gross_salary        BIGINT       NOT NULL,
  bonus               BIGINT       NOT NULL,
  penalty             BIGINT       NOT NULL,
  insurance           BIGINT       NOT NULL,
  dependents_count    INT          NOT NULL,
  tax_method          ENUM('FLAT', 'PROGRESSIVE') NOT NULL,
  taxable_income      BIGINT       NOT NULL,
  personal_income_tax BIGINT       NOT NULL,
  net_salary          BIGINT       NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_payslips_period_user UNIQUE (period_id, user_id),
  CONSTRAINT fk_payslips_period FOREIGN KEY (period_id) REFERENCES payroll_periods (id),
  CONSTRAINT fk_payslips_user FOREIGN KEY (user_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_payslips_user ON payslips (user_id);
