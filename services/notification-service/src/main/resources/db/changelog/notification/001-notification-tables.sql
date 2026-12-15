--liquibase formatted sql

--changeset marketx:notification-001
CREATE TABLE notifications (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id       BIGINT       NOT NULL,
  type          VARCHAR(20)  NOT NULL,
  title         VARCHAR(100) NOT NULL,
  message       VARCHAR(500) NOT NULL,
  link          VARCHAR(200) NULL,
  source_event  VARCHAR(36)  NOT NULL,
  is_read       BOOLEAN      NOT NULL DEFAULT FALSE,
  created_at    DATETIME(6)  NOT NULL,
  read_at       DATETIME(6)  NULL,
  CONSTRAINT uk_notif_event_user UNIQUE (source_event, user_id),
  INDEX ix_notif_user (user_id, is_read, id)
);
--rollback DROP TABLE notifications;
