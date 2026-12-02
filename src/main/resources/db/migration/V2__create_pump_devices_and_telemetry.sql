CREATE TABLE pump_devices (
    id            VARCHAR(36)  PRIMARY KEY,
    device_id     VARCHAR(64)  NOT NULL,
    owner_user_id VARCHAR(36)  NOT NULL REFERENCES users (id),
    name          VARCHAR(100),
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    last_seen_at  TIMESTAMP(6) WITH TIME ZONE,
    CONSTRAINT uk_pump_devices_device_id UNIQUE (device_id)
);

CREATE INDEX idx_pump_devices_owner ON pump_devices (owner_user_id);

CREATE TABLE pump_telemetry (
    id             BIGSERIAL    PRIMARY KEY,
    pump_device_id VARCHAR(36)  NOT NULL REFERENCES pump_devices (id) ON DELETE CASCADE,
    recorded_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    received_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    voltage_r      DOUBLE PRECISION NOT NULL,
    voltage_y      DOUBLE PRECISION NOT NULL,
    voltage_b      DOUBLE PRECISION NOT NULL,
    current_r      DOUBLE PRECISION NOT NULL,
    current_y      DOUBLE PRECISION NOT NULL,
    current_b      DOUBLE PRECISION NOT NULL,
    frequency      DOUBLE PRECISION NOT NULL,
    fault          INTEGER      NOT NULL,
    power_r        DOUBLE PRECISION,
    power_y        DOUBLE PRECISION,
    power_b        DOUBLE PRECISION,
    power_total    DOUBLE PRECISION,
    -- QoS 1 can redeliver a message; the same device reading is stored once.
    CONSTRAINT uk_pump_telemetry_device_time UNIQUE (pump_device_id, recorded_at)
);
