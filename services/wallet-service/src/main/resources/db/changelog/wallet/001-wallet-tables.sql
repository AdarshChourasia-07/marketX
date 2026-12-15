--liquibase formatted sql

--changeset marketx:wallet-001
CREATE TABLE wallets (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id          BIGINT        NOT NULL,
  total_balance    DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  blocked_balance  DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  status           VARCHAR(10)   NOT NULL DEFAULT 'ACTIVE',
  created_at       DATETIME(6)   NOT NULL,
  updated_at       DATETIME(6)   NOT NULL,
  version          INT           NOT NULL DEFAULT 0,
  CONSTRAINT uk_wallets_user UNIQUE (user_id),
  CONSTRAINT ck_wallets_total   CHECK (total_balance >= 0),
  CONSTRAINT ck_wallets_blocked CHECK (blocked_balance >= 0 AND blocked_balance <= total_balance)
);
--rollback DROP TABLE wallets;

--changeset marketx:wallet-002
CREATE TABLE fund_blocks (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  wallet_id   BIGINT        NOT NULL,
  reference   VARCHAR(60)   NOT NULL,
  amount      DECIMAL(15,2) NOT NULL,
  remaining   DECIMAL(15,2) NOT NULL,
  debited     DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  status      VARCHAR(10)   NOT NULL,
  created_at  DATETIME(6)   NOT NULL,
  updated_at  DATETIME(6)   NOT NULL,
  CONSTRAINT uk_blocks_reference UNIQUE (reference),
  CONSTRAINT ck_blocks_status CHECK (status IN ('ACTIVE','SETTLED','RELEASED')),
  CONSTRAINT fk_blocks_wallet FOREIGN KEY (wallet_id) REFERENCES wallets(id)
);
--rollback DROP TABLE fund_blocks;

--changeset marketx:wallet-003
CREATE TABLE ledger_entries (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  wallet_id      BIGINT        NOT NULL,
  entry_type     VARCHAR(10)   NOT NULL,
  amount         DECIMAL(15,2) NOT NULL,
  total_after    DECIMAL(15,2) NOT NULL,
  blocked_after  DECIMAL(15,2) NOT NULL,
  reference      VARCHAR(60)   NOT NULL,
  description    VARCHAR(200)  NULL,
  created_at     DATETIME(6)   NOT NULL,
  CONSTRAINT ck_ledger_type   CHECK (entry_type IN ('ADD','WITHDRAW','BLOCK','RELEASE','DEBIT','CREDIT')),
  CONSTRAINT ck_ledger_amount CHECK (amount > 0),
  CONSTRAINT fk_ledger_wallet FOREIGN KEY (wallet_id) REFERENCES wallets(id),
  INDEX ix_ledger_wallet_time (wallet_id, created_at),
  INDEX ix_ledger_reference (reference, entry_type)
);
--rollback DROP TABLE ledger_entries;
