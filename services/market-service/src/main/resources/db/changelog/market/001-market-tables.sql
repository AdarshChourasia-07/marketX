--liquibase formatted sql

--changeset marketx:market-001
CREATE TABLE companies (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  symbol        VARCHAR(10)   NOT NULL,
  name          VARCHAR(120)  NOT NULL,
  sector        VARCHAR(20)   NOT NULL,
  face_value    DECIMAL(8,2)  NOT NULL,
  total_shares  BIGINT        NOT NULL,
  description   VARCHAR(1000) NULL,
  logo_color    VARCHAR(7)    NULL,
  status        VARCHAR(10)   NOT NULL DEFAULT 'UNLISTED',
  base_price    DECIMAL(12,2) NULL,
  volatility    VARCHAR(6)    NOT NULL DEFAULT 'MEDIUM',
  circuit_pct   DECIMAL(4,2)  NOT NULL DEFAULT 20.00,
  halt_reason   VARCHAR(200)  NULL,
  listed_on     DATE          NULL,
  created_at    DATETIME(6)   NOT NULL,
  updated_at    DATETIME(6)   NOT NULL,
  CONSTRAINT uk_companies_symbol UNIQUE (symbol),
  CONSTRAINT ck_companies_status CHECK (status IN ('UNLISTED','LISTED','HALTED','DELISTED')),
  CONSTRAINT ck_companies_vol CHECK (volatility IN ('LOW','MEDIUM','HIGH'))
);
--rollback DROP TABLE companies;

--changeset marketx:market-002
CREATE TABLE daily_prices (
  company_id   BIGINT        NOT NULL,
  trade_date   DATE          NOT NULL,
  open_price   DECIMAL(12,2) NOT NULL,
  high_price   DECIMAL(12,2) NOT NULL,
  low_price    DECIMAL(12,2) NOT NULL,
  close_price  DECIMAL(12,2) NOT NULL,
  prev_close   DECIMAL(12,2) NOT NULL,
  volume       BIGINT        NOT NULL DEFAULT 0,
  turnover     DECIMAL(18,2) NOT NULL DEFAULT 0.00,
  PRIMARY KEY (company_id, trade_date),
  CONSTRAINT fk_daily_company FOREIGN KEY (company_id) REFERENCES companies(id),
  INDEX ix_daily_date (trade_date)
);
--rollback DROP TABLE daily_prices;

--changeset marketx:market-003
CREATE TABLE candles_1m (
  company_id    BIGINT        NOT NULL,
  bucket_start  DATETIME(6)   NOT NULL,
  open_price    DECIMAL(12,2) NOT NULL,
  high_price    DECIMAL(12,2) NOT NULL,
  low_price     DECIMAL(12,2) NOT NULL,
  close_price   DECIMAL(12,2) NOT NULL,
  volume        BIGINT        NOT NULL DEFAULT 0,
  PRIMARY KEY (company_id, bucket_start),
  INDEX ix_candles_time (bucket_start)
);
--rollback DROP TABLE candles_1m;

--changeset marketx:market-004
CREATE TABLE market_holidays (
  holiday_date  DATE         PRIMARY KEY,
  name          VARCHAR(100) NOT NULL
);
--rollback DROP TABLE market_holidays;

--changeset marketx:market-005 context:!prod
INSERT INTO companies (symbol,name,sector,face_value,total_shares,description,logo_color,status,base_price,volatility,circuit_pct,listed_on,created_at,updated_at) VALUES
('MXTECH','MarketX Technologies Ltd','IT',10,250000000,'Cloud platforms and trading technology for capital markets.','#2962FF','LISTED',1450.00,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('CODEWAVE','Codewave Systems Ltd','IT',5,180000000,'IT services and enterprise software for banks and insurers.','#00897B','LISTED',820.00,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('INFYRA','Infyra Digital Ltd','IT',5,320000000,'Large-cap digital transformation and consulting company.','#3949AB','LISTED',1675.00,'LOW',20.00,'2024-04-01',NOW(6),NOW(6)),
('DATAMINT','DataMint Analytics Ltd','IT',2,90000000,'Data engineering, analytics and AI products.','#8E24AA','LISTED',540.00,'HIGH',20.00,'2024-04-01',NOW(6),NOW(6)),
('QUBITX','Qubit X Labs Ltd','IT',10,40000000,'Quantum-ready security and chip design start-up turned mid-cap.','#5E35B1','LISTED',3480.00,'HIGH',20.00,'2024-04-01',NOW(6),NOW(6)),
('BHARATBK','Bharat Bank Ltd','BANKING',2,900000000,'One of the largest retail banks with 6,000 branches.','#1565C0','LISTED',612.00,'LOW',20.00,'2024-04-01',NOW(6),NOW(6)),
('SHIVFIN','Shivam Finance Ltd','BANKING',2,300000000,'Vehicle and gold loans across tier-2 and tier-3 cities.','#EF6C00','LISTED',288.00,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('NOVABANK','Nova Bank Ltd','BANKING',1,500000000,'Private bank known for digital-first corporate banking.','#0277BD','LISTED',1520.00,'LOW',20.00,'2024-04-01',NOW(6),NOW(6)),
('KAVERIBK','Kaveri Bank Ltd','BANKING',10,1200000000,'Public sector bank focused on southern India.','#00838F','LISTED',96.40,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('UDAYCAP','Uday Capital Ltd','BANKING',10,80000000,'Wealth management and broking.','#6D4C41','LISTED',1880.00,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('AYURGEN','Ayurgen Pharma Ltd','PHARMA',1,120000000,'Generic medicines exported to 60 countries.','#2E7D32','LISTED',2340.00,'LOW',20.00,'2024-04-01',NOW(6),NOW(6)),
('MEDIQ','MediQ Labs Ltd','PHARMA',2,150000000,'Diagnostics chain with 900 collection centres.','#43A047','LISTED',735.00,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('SUNCURE','Suncure Healthcare Ltd','PHARMA',5,110000000,'Speciality hospitals and pharmacy retail.','#F9A825','LISTED',1185.00,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('VAIDYA','Vaidya Biotech Ltd','PHARMA',10,95000000,'Biosimilars and vaccine research.','#558B2F','LISTED',455.00,'HIGH',20.00,'2024-04-01',NOW(6),NOW(6)),
('VELOCITY','Velocity Motors Ltd','AUTO',2,400000000,'Passenger cars and SUVs.','#C62828','LISTED',945.00,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('RATHMTR','Rath Motors Ltd','AUTO',5,60000000,'Two-wheelers and premium motorcycles.','#AD1457','LISTED',4380.00,'LOW',20.00,'2024-04-01',NOW(6),NOW(6)),
('ELECTRA','Electra EV Ltd','AUTO',1,250000000,'Electric scooters and battery packs.','#00BFA5','LISTED',412.00,'HIGH',20.00,'2024-04-01',NOW(6),NOW(6)),
('SURYAPWR','Surya Power Ltd','ENERGY',10,700000000,'Solar parks and power transmission.','#FF8F00','LISTED',238.00,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('NEELGAS','Neel Gas Ltd','ENERGY',10,450000000,'City gas distribution.','#1E88E5','LISTED',167.25,'LOW',20.00,'2024-04-01',NOW(6),NOW(6)),
('ORBITOIL','Orbit Oil Ltd','ENERGY',10,650000000,'Refining and petrochemicals conglomerate.','#37474F','LISTED',2895.00,'LOW',20.00,'2024-04-01',NOW(6),NOW(6)),
('HARITEN','Harit Energy Ltd','ENERGY',2,1500000000,'Wind and green hydrogen projects.','#7CB342','LISTED',52.80,'HIGH',20.00,'2024-04-01',NOW(6),NOW(6)),
('AMRITFD','Amrit Foods Ltd','FMCG',1,90000000,'Packaged foods, dairy and snacks.','#D84315','LISTED',3120.00,'LOW',20.00,'2024-04-01',NOW(6),NOW(6)),
('GHARSE','Ghar Se Consumer Ltd','FMCG',1,210000000,'Home care and personal care brands.','#8D6E63','LISTED',665.00,'LOW',20.00,'2024-04-01',NOW(6),NOW(6)),
('PURESIP','Puresip Beverages Ltd','FMCG',2,130000000,'Packaged water and juices.','#039BE5','LISTED',1340.00,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('LOHASTL','Loha Steel Ltd','METALS',1,1100000000,'Integrated steel producer.','#546E7A','LISTED',154.60,'HIGH',20.00,'2024-04-01',NOW(6),NOW(6)),
('TAMRA','Tamra Copper Ltd','METALS',5,200000000,'Copper smelting and wires.','#BF360C','LISTED',708.00,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('ZINKO','Zinko Metals Ltd','METALS',2,420000000,'Zinc, lead and silver mining.','#78909C','LISTED',389.00,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('JODOTEL','Jodo Telecom Ltd','TELECOM',5,550000000,'4G/5G mobile network with 300 million users.','#E53935','LISTED',1210.00,'LOW',20.00,'2024-04-01',NOW(6),NOW(6)),
('SANDESH','Sandesh Networks Ltd','TELECOM',10,900000000,'Broadband and enterprise connectivity.','#FB8C00','LISTED',74.35,'HIGH',20.00,'2024-04-01',NOW(6),NOW(6)),
('AKASHCOM','Akash Communications Ltd','TELECOM',5,70000000,'Satellite and tower infrastructure.','#3F51B5','LISTED',2015.00,'MEDIUM',20.00,'2024-04-01',NOW(6),NOW(6)),
('MXGREEN','MX Green Energy Ltd','ENERGY',10,50000000,'Rooftop solar and EV charging network. Coming to market through its IPO.','#43A047','UNLISTED',NULL,'MEDIUM',20.00,NULL,NOW(6),NOW(6)),
('NOVAROBO','Nova Robotics Ltd','IT',10,30000000,'Warehouse robots and automation software. Available for a new IPO.','#7E57C2','UNLISTED',NULL,'MEDIUM',20.00,NULL,NOW(6),NOW(6));
--rollback DELETE FROM companies;

--changeset marketx:market-006 context:!prod
INSERT INTO market_holidays (holiday_date, name) VALUES
('2026-01-26','Republic Day'),
('2026-10-02','Gandhi Jayanti'),
('2026-12-25','Christmas'),
('2027-01-26','Republic Day'),
('2027-08-16','Independence Day (observed)');
--rollback DELETE FROM market_holidays;
