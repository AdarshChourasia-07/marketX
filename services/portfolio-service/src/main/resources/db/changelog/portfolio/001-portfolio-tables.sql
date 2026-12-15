--liquibase formatted sql

--changeset marketx:portfolio-001
CREATE TABLE holdings (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id          BIGINT        NOT NULL,
  symbol           VARCHAR(10)   NOT NULL,
  quantity         INT           NOT NULL DEFAULT 0,
  locked_quantity  INT           NOT NULL DEFAULT 0,
  avg_price        DECIMAL(14,4) NOT NULL DEFAULT 0,
  invested_amount  DECIMAL(15,2) NOT NULL DEFAULT 0.00,
  created_at       DATETIME(6)   NOT NULL,
  updated_at       DATETIME(6)   NOT NULL,
  version          INT           NOT NULL DEFAULT 0,
  CONSTRAINT uk_holdings_user_symbol UNIQUE (user_id, symbol),
  CONSTRAINT ck_holdings_qty CHECK (quantity >= 0 AND locked_quantity >= 0 AND locked_quantity <= quantity)
);
--rollback DROP TABLE holdings;

--changeset marketx:portfolio-002
CREATE TABLE share_locks (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  holding_id  BIGINT      NOT NULL,
  reference   VARCHAR(60) NOT NULL,
  quantity    INT         NOT NULL,
  status      VARCHAR(10) NOT NULL,
  created_at  DATETIME(6) NOT NULL,
  updated_at  DATETIME(6) NOT NULL,
  CONSTRAINT uk_locks_reference UNIQUE (reference),
  CONSTRAINT ck_locks_status CHECK (status IN ('ACTIVE','CONSUMED','RELEASED')),
  CONSTRAINT fk_locks_holding FOREIGN KEY (holding_id) REFERENCES holdings(id)
);
--rollback DROP TABLE share_locks;

--changeset marketx:portfolio-003
CREATE TABLE holding_transactions (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT        NOT NULL,
  symbol      VARCHAR(10)   NOT NULL,
  txn_type    VARCHAR(12)   NOT NULL,
  quantity    INT           NOT NULL,
  price       DECIMAL(12,2) NOT NULL,
  source_ref  VARCHAR(60)   NOT NULL,
  created_at  DATETIME(6)   NOT NULL,
  CONSTRAINT ck_htx_type CHECK (txn_type IN ('BUY','SELL','IPO_ALLOT','TRANSFER_IN')),
  CONSTRAINT uk_htx_source UNIQUE (source_ref, txn_type),
  INDEX ix_htx_user_symbol (user_id, symbol, id)
);
--rollback DROP TABLE holding_transactions;

--changeset marketx:portfolio-004
CREATE TABLE realized_trades (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id         BIGINT        NOT NULL,
  symbol          VARCHAR(10)   NOT NULL,
  order_id        BIGINT        NOT NULL,
  quantity        INT           NOT NULL,
  avg_buy_price   DECIMAL(14,4) NOT NULL,
  sell_price      DECIMAL(12,2) NOT NULL,
  charges         DECIMAL(15,2) NOT NULL,
  realized_pnl    DECIMAL(15,2) NOT NULL,
  financial_year  VARCHAR(7)    NOT NULL,
  sold_at         DATETIME(6)   NOT NULL,
  CONSTRAINT uk_realized_order UNIQUE (order_id),
  INDEX ix_realized_user_fy (user_id, financial_year)
);
--rollback DROP TABLE realized_trades;

--changeset marketx:portfolio-005
CREATE TABLE watchlists (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT      NOT NULL,
  name        VARCHAR(40) NOT NULL,
  sort_order  INT         NOT NULL,
  created_at  DATETIME(6) NOT NULL,
  CONSTRAINT uk_watchlists_user_name UNIQUE (user_id, name)
);
--rollback DROP TABLE watchlists;

--changeset marketx:portfolio-006
CREATE TABLE watchlist_items (
  watchlist_id  BIGINT      NOT NULL,
  symbol        VARCHAR(10) NOT NULL,
  sort_order    INT         NOT NULL,
  added_at      DATETIME(6) NOT NULL,
  PRIMARY KEY (watchlist_id, symbol),
  CONSTRAINT fk_items_watchlist FOREIGN KEY (watchlist_id) REFERENCES watchlists(id) ON DELETE CASCADE
);
--rollback DROP TABLE watchlist_items;
