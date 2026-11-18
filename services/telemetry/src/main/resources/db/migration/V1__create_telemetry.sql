-- Último estado de telemetría por recurso.
CREATE TABLE IF NOT EXISTS vehicle_telemetry (
    vehicle_id           UUID             PRIMARY KEY,
    vehicle_type         VARCHAR(20)      NOT NULL,
    zone_id              VARCHAR(50),
    battery_level        INTEGER          NOT NULL CHECK (battery_level BETWEEN 0 AND 100),
    latitude             DOUBLE PRECISION,
    longitude            DOUBLE PRECISION,
    km_total             DOUBLE PRECISION NOT NULL DEFAULT 0,
    uses_since_review    INTEGER          NOT NULL DEFAULT 0,
    has_fault            BOOLEAN          NOT NULL DEFAULT FALSE,
    low_battery_notified BOOLEAN          NOT NULL DEFAULT FALSE,
    last_reading_at      TIMESTAMP WITH TIME ZONE NOT NULL
);

-- Histórico de lecturas (append-only).
CREATE TABLE IF NOT EXISTS telemetry_readings (
    id            BIGSERIAL        PRIMARY KEY,
    vehicle_id    UUID             NOT NULL,
    battery_level INTEGER          NOT NULL,
    latitude      DOUBLE PRECISION,
    longitude     DOUBLE PRECISION,
    zone_id       VARCHAR(50),
    km_delta      DOUBLE PRECISION,
    has_fault     BOOLEAN,
    recorded_at   TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_readings_vehicle_time ON telemetry_readings (vehicle_id, recorded_at DESC);

-- Idempotencia del consumidor de eventos.
CREATE TABLE IF NOT EXISTS processed_events (
    event_id     VARCHAR(64) PRIMARY KEY,
    event_type   VARCHAR(80) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
