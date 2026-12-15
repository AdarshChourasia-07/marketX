--liquibase formatted sql

--changeset marketx:order-001
CREATE TABLE orders (
  id                 BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id            BIGINT        NOT NULL,
  client_request_id  VARCHAR(64)   NOT NULL,
  symbol             VARCHAR(10)   NOT NULL,
  side               VARCHAR(4)    NOT NULL,
  order_type         VARCHAR(10)   NOT NULL DEFAULT 'MARKET',
  quantity           INT           NOT NULL,
  quote_price        DECIMAL(12,2) NULL,
  reserved_amount    DECIMAL(15,2) NULL,
  fill_price         DECIMAL(12,2) NULL,
  gross_amount       DECIMAL(15,2) NULL,
  brokerage          DECIMAL(15,2) NULL,
  stt                DECIMAL(15,2) NULL,
  exchange_fee       DECIMAL(15,2) NULL,
  gst                DECIMAL(15,2) NULL,
  stamp_duty         DECIMAL(15,2) NULL,
  total_charges      DECIMAL(15,2) NULL,
  net_amount         DECIMAL(15,2) NULL,
  status             VARCHAR(10)   NOT NULL,
  reason_code        VARCHAR(40)   NULL,
  trade_date         DATE          NOT NULL,
  placed_at          DATETIME(6)   NOT NULL,
  executed_at        DATETIME(6)   NULL,
  updated_at         DATETIME(6)   NOT NULL,
  version            INT           NOT NULL DEFAULT 0,
  CONSTRAINT uk_orders_client_req UNIQUE (user_id, client_request_id),
  CONSTRAINT ck_orders_side   CHECK (side IN ('BUY','SELL')),
  CONSTRAINT ck_orders_status CHECK (status IN ('PLACED','RESERVED','EXECUTED','REJECTED','CANCELLED','FAILED')),
  CONSTRAINT ck_orders_qty    CHECK (quantity BETWEEN 1 AND 10000),
  INDEX ix_orders_user_id (user_id, id),
  INDEX ix_orders_status_updated (status, updated_at),
  INDEX ix_orders_trade_date (trade_date, status)
);
--rollback DROP TABLE orders;

--changeset marketx:order-002
CREATE TABLE order_events (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  order_id     BIGINT       NOT NULL,
  from_status  VARCHAR(10)  NULL,
  to_status    VARCHAR(10)  NOT NULL,
  detail       VARCHAR(300) NULL,
  created_at   DATETIME(6)  NOT NULL,
  CONSTRAINT fk_events_order FOREIGN KEY (order_id) REFERENCES orders(id),
  INDEX ix_events_order (order_id)
);
--rollback DROP TABLE order_events;
