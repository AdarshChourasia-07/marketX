--liquibase formatted sql

--changeset marketx:ipo-001
CREATE TABLE ipos (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  symbol           VARCHAR(10)   NOT NULL,
  company_name     VARCHAR(120)  NOT NULL,
  sector           VARCHAR(20)   NULL,
  description      VARCHAR(1000) NULL,
  price_band_low   DECIMAL(12,2) NOT NULL,
  price_band_high  DECIMAL(12,2) NOT NULL,
  lot_size         INT           NOT NULL,
  shares_offered   BIGINT        NOT NULL,
  max_lots_retail  INT           NOT NULL DEFAULT 13,
  open_date        DATE          NOT NULL,
  close_date       DATE          NOT NULL,
  allotment_date   DATE          NOT NULL,
  listing_date     DATE          NOT NULL,
  issue_price      DECIMAL(12,2) NULL,
  listing_price    DECIMAL(12,2) NULL,
  lots_bid_total   BIGINT        NOT NULL DEFAULT 0,
  applicants       INT           NOT NULL DEFAULT 0,
  status           VARCHAR(10)   NOT NULL DEFAULT 'DRAFT',
  created_by       BIGINT        NOT NULL,
  created_at       DATETIME(6)   NOT NULL,
  updated_at       DATETIME(6)   NOT NULL,
  version          INT           NOT NULL DEFAULT 0,
  CONSTRAINT ck_ipos_band   CHECK (price_band_high >= price_band_low),
  CONSTRAINT ck_ipos_dates  CHECK (close_date >= open_date AND allotment_date >= close_date AND listing_date >= allotment_date),
  CONSTRAINT ck_ipos_status CHECK (status IN ('DRAFT','UPCOMING','OPEN','CLOSED','ALLOTTED','LISTED','CANCELLED')),
  INDEX ix_ipos_status (status, open_date)
);
--rollback DROP TABLE ipos;

--changeset marketx:ipo-002
CREATE TABLE ipo_bids (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  ipo_id          BIGINT        NOT NULL,
  user_id         BIGINT        NOT NULL,
  lots            INT           NOT NULL,
  bid_price       DECIMAL(12,2) NOT NULL,
  cut_off         BOOLEAN       NOT NULL DEFAULT FALSE,
  blocked_amount  DECIMAL(15,2) NOT NULL,
  status          VARCHAR(12)   NOT NULL,
  created_at      DATETIME(6)   NOT NULL,
  updated_at      DATETIME(6)   NOT NULL,
  version         INT           NOT NULL DEFAULT 0,
  CONSTRAINT uk_bids_ipo_user UNIQUE (ipo_id, user_id),
  CONSTRAINT ck_bids_status CHECK (status IN ('ACTIVE','WITHDRAWN','INELIGIBLE','ALLOTTED','NOT_ALLOTTED','CANCELLED')),
  CONSTRAINT fk_bids_ipo FOREIGN KEY (ipo_id) REFERENCES ipos(id),
  INDEX ix_bids_user (user_id)
);
--rollback DROP TABLE ipo_bids;

--changeset marketx:ipo-003
CREATE TABLE allotments (
  bid_id           BIGINT PRIMARY KEY,
  ipo_id           BIGINT        NOT NULL,
  user_id          BIGINT        NOT NULL,
  lots_allotted    INT           NOT NULL,
  shares_allotted  INT           NOT NULL,
  amount_debited   DECIMAL(15,2) NOT NULL,
  amount_released  DECIMAL(15,2) NOT NULL,
  allotted_at      DATETIME(6)   NOT NULL,
  CONSTRAINT fk_allot_bid FOREIGN KEY (bid_id) REFERENCES ipo_bids(id),
  INDEX ix_allot_ipo (ipo_id)
);
--rollback DROP TABLE allotments;

--changeset marketx:ipo-004 context:!prod
-- An IPO that is open from the first start, so you can apply straight away (dates relative to install day).
INSERT INTO ipos (symbol, company_name, sector, description, price_band_low, price_band_high, lot_size, shares_offered,
                  max_lots_retail, open_date, close_date, allotment_date, listing_date, status, created_by, created_at, updated_at)
VALUES ('MXGREEN', 'MX Green Energy Ltd', 'ENERGY',
        'Rooftop solar and EV charging network across 40 cities. Proceeds fund 1,200 new charging hubs.',
        190.00, 200.00, 75, 1500000, 13,
        CURDATE(), CURDATE() + INTERVAL 3 DAY, CURDATE() + INTERVAL 4 DAY, CURDATE() + INTERVAL 6 DAY,
        'OPEN', 1, NOW(6), NOW(6));
--rollback DELETE FROM ipos WHERE symbol = 'MXGREEN';
