--liquibase formatted sql

--changeset marketx:auth-001
CREATE TABLE users (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  email          VARCHAR(254) NOT NULL,
  mobile         VARCHAR(10)  NOT NULL,
  full_name      VARCHAR(100) NOT NULL,
  date_of_birth  DATE         NOT NULL,
  password_hash  VARCHAR(72)  NOT NULL,
  role           VARCHAR(20)  NOT NULL,
  status         VARCHAR(10)  NOT NULL DEFAULT 'ACTIVE',
  created_at     DATETIME(6)  NOT NULL,
  updated_at     DATETIME(6)  NOT NULL,
  version        INT          NOT NULL DEFAULT 0,
  CONSTRAINT uk_users_email  UNIQUE (email),
  CONSTRAINT uk_users_mobile UNIQUE (mobile),
  CONSTRAINT ck_users_role   CHECK (role IN ('INVESTOR','ADMIN')),
  CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE','LOCKED'))
);
--rollback DROP TABLE users;

--changeset marketx:auth-002
CREATE TABLE kyc_details (
  user_id       BIGINT PRIMARY KEY,
  pan           VARCHAR(10) NULL,
  status        VARCHAR(10) NOT NULL DEFAULT 'PENDING',
  submitted_at  DATETIME(6) NULL,
  verified_at   DATETIME(6) NULL,
  CONSTRAINT uk_kyc_pan UNIQUE (pan),
  CONSTRAINT ck_kyc_status CHECK (status IN ('PENDING','SUBMITTED','VERIFIED','REJECTED')),
  CONSTRAINT fk_kyc_user FOREIGN KEY (user_id) REFERENCES users(id)
);
--rollback DROP TABLE kyc_details;

--changeset marketx:auth-003
CREATE TABLE refresh_tokens (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id      BIGINT      NOT NULL,
  token_hash   VARCHAR(64) NOT NULL,
  family_id    VARCHAR(36) NOT NULL,
  expires_at   DATETIME(6) NOT NULL,
  revoked_at   DATETIME(6) NULL,
  created_at   DATETIME(6) NOT NULL,
  CONSTRAINT uk_refresh_hash UNIQUE (token_hash),
  CONSTRAINT fk_refresh_user FOREIGN KEY (user_id) REFERENCES users(id),
  INDEX ix_refresh_family (family_id),
  INDEX ix_refresh_user (user_id, revoked_at)
);
--rollback DROP TABLE refresh_tokens;

--changeset marketx:auth-004
CREATE TABLE login_attempts (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  email         VARCHAR(254) NOT NULL,
  ip_address    VARCHAR(45)  NOT NULL,
  success       BOOLEAN      NOT NULL,
  attempted_at  DATETIME(6)  NOT NULL,
  INDEX ix_login_email_time (email, attempted_at)
);
--rollback DROP TABLE login_attempts;

--changeset marketx:auth-005
CREATE TABLE signing_keys (
  kid          VARCHAR(36) PRIMARY KEY,
  public_key   TEXT        NOT NULL,
  private_key  TEXT        NOT NULL,
  created_at   DATETIME(6) NOT NULL
);
--rollback DROP TABLE signing_keys;
