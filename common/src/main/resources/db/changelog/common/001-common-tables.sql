--liquibase formatted sql

--changeset marketx:common-001
CREATE TABLE outbox (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  event_id      VARCHAR(36)  NOT NULL,
  topic         VARCHAR(100) NOT NULL,
  message_key   VARCHAR(100) NOT NULL,
  event_type    VARCHAR(60)  NOT NULL,
  payload       MEDIUMTEXT   NOT NULL,
  status        VARCHAR(10)  NOT NULL DEFAULT 'NEW',
  attempts      INT          NOT NULL DEFAULT 0,
  created_at    DATETIME(6)  NOT NULL,
  published_at  DATETIME(6)  NULL,
  CONSTRAINT uk_outbox_event UNIQUE (event_id),
  CONSTRAINT ck_outbox_status CHECK (status IN ('NEW','SENT','FAILED')),
  INDEX ix_outbox_status_id (status, id)
);
--rollback DROP TABLE outbox;

--changeset marketx:common-002
CREATE TABLE processed_events (
  event_id      VARCHAR(36)  PRIMARY KEY,
  event_type    VARCHAR(60)  NOT NULL,
  processed_at  DATETIME(6)  NOT NULL
);
--rollback DROP TABLE processed_events;
