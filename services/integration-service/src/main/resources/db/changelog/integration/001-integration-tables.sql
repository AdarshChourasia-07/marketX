--liquibase formatted sql

--changeset marketx:integration-001
CREATE TABLE eod_job_runs (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  job_name      VARCHAR(40)  NOT NULL,
  run_key       VARCHAR(100) NOT NULL,
  status        VARCHAR(10)  NOT NULL,
  records_in    INT          NOT NULL DEFAULT 0,
  records_out   INT          NOT NULL DEFAULT 0,
  error_count   INT          NOT NULL DEFAULT 0,
  error_detail  TEXT         NULL,
  output_file   VARCHAR(300) NULL,
  started_at    DATETIME(6)  NOT NULL,
  finished_at   DATETIME(6)  NULL,
  CONSTRAINT ck_eod_status CHECK (status IN ('RUNNING','SUCCESS','FAILED')),
  INDEX ix_eod_job_key (job_name, run_key)
);
--rollback DROP TABLE eod_job_runs;

--changeset marketx:integration-002
CREATE TABLE contract_notes (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id        BIGINT        NOT NULL,
  trade_date     DATE          NOT NULL,
  file_path      VARCHAR(300)  NOT NULL,
  trade_count    INT           NOT NULL,
  buy_value      DECIMAL(15,2) NOT NULL,
  sell_value     DECIMAL(15,2) NOT NULL,
  total_charges  DECIMAL(15,2) NOT NULL,
  created_at     DATETIME(6)   NOT NULL,
  CONSTRAINT uk_cn_user_date UNIQUE (user_id, trade_date)
);
--rollback DROP TABLE contract_notes;
