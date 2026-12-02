CREATE TABLE users (
    id                VARCHAR(36)  PRIMARY KEY,
    mobile_number     VARCHAR(10)  NOT NULL,
    first_name        VARCHAR(255),
    last_name         VARCHAR(255),
    village           VARCHAR(255),
    taluka            VARCHAR(255),
    district          VARCHAR(255),
    state             VARCHAR(255),
    pincode           VARCHAR(6),
    profile_completed BOOLEAN      NOT NULL DEFAULT FALSE,
    active            BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP(6) WITH TIME ZONE,
    last_login_at     TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT uk_users_mobile_number UNIQUE (mobile_number)
);

CREATE TABLE otp_verifications (
    id            VARCHAR(36)  PRIMARY KEY,
    mobile_number VARCHAR(10)  NOT NULL,
    otp_hash      VARCHAR(100) NOT NULL,
    expires_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    attempts      INTEGER      NOT NULL DEFAULT 0,
    verified      BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL
);

-- Lookup of the latest active OTP for a number.
CREATE INDEX idx_otp_mobile_active ON otp_verifications (mobile_number, created_at DESC) WHERE verified = FALSE;
-- Periodic purge of expired rows.
CREATE INDEX idx_otp_expires_at ON otp_verifications (expires_at);
