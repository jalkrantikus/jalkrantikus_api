-- Commands sent from the API to a pump gateway over MQTT (pumps/{deviceId}/commands),
-- with the outcome the gateway reports back on pumps/{deviceId}/acks.
CREATE TABLE pump_commands (
    id                VARCHAR(36)  PRIMARY KEY,
    pump_device_id    VARCHAR(36)  NOT NULL REFERENCES pump_devices (id) ON DELETE CASCADE,
    issued_by_user_id VARCHAR(36)  NOT NULL REFERENCES users (id),
    type              VARCHAR(32)  NOT NULL,
    params            TEXT         NOT NULL,
    -- PENDING, SENT, ACKNOWLEDGED, DONE, FAILED, EXPIRED
    status            VARCHAR(16)  NOT NULL,
    created_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    expires_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    sent_at           TIMESTAMP(6) WITH TIME ZONE,
    acked_at          TIMESTAMP(6) WITH TIME ZONE,
    completed_at      TIMESTAMP(6) WITH TIME ZONE,
    result_message    VARCHAR(500)
);

-- Recent commands of one pump (history and the per-minute limit).
CREATE INDEX idx_pump_commands_device_created ON pump_commands (pump_device_id, created_at DESC);
-- The expiry job looks only at commands still waiting for the pump.
CREATE INDEX idx_pump_commands_open_expiry ON pump_commands (expires_at)
    WHERE status IN ('PENDING', 'SENT', 'ACKNOWLEDGED');
