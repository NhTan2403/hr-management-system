-- V11: M9 Nội quy, chính sách, thông báo.
-- published_at: thời điểm công bố; trống = bản nháp, ở tương lai = hẹn giờ (nhân viên chưa thấy).
-- effective_date: ngày có hiệu lực (nội quy, chính sách); trống với thông báo thường.
CREATE TABLE announcements (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  created_at      DATETIME(6)  NOT NULL,
  updated_at      DATETIME(6)  NOT NULL,
  title           VARCHAR(200) NOT NULL,
  content         TEXT         NOT NULL,
  category        ENUM('NOTICE', 'POLICY', 'REGULATION') NOT NULL,
  pinned          BOOLEAN      NOT NULL DEFAULT FALSE,
  published_at    DATETIME(6)  DEFAULT NULL,
  effective_date  DATE         DEFAULT NULL,
  created_by      BIGINT       DEFAULT NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_ann_created_by FOREIGN KEY (created_by) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_ann_published ON announcements (published_at);

-- Nhân viên xác nhận đã đọc (nội quy phải được thông báo tới người lao động).
CREATE TABLE announcement_reads (
  id               BIGINT      NOT NULL AUTO_INCREMENT,
  announcement_id  BIGINT      NOT NULL,
  user_id          BIGINT      NOT NULL,
  read_at          DATETIME(6) NOT NULL,
  PRIMARY KEY (id),
  CONSTRAINT uk_ann_read UNIQUE (announcement_id, user_id),
  CONSTRAINT fk_ann_read_ann FOREIGN KEY (announcement_id) REFERENCES announcements (id),
  CONSTRAINT fk_ann_read_user FOREIGN KEY (user_id) REFERENCES users (id)
) DEFAULT CHARSET = utf8mb4;

CREATE INDEX idx_ann_read_user ON announcement_reads (user_id);
