-- Historial de eventos de dominio (append-only). Servicio independiente con su propia base de datos.
CREATE TABLE IF NOT EXISTS history_events (
    event_id       VARCHAR(64)  PRIMARY KEY,
    event_type     VARCHAR(80)  NOT NULL,
    source         VARCHAR(50),
    category       VARCHAR(20)  NOT NULL,
    correlation_id VARCHAR(64),
    occurred_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    user_id        VARCHAR(64),
    vehicle_id     VARCHAR(64),
    zone_id        VARCHAR(50),
    reference_id   VARCHAR(64),
    payload        JSONB,
    recorded_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_history_user        ON history_events (user_id, occurred_at DESC);
CREATE INDEX IF NOT EXISTS idx_history_vehicle     ON history_events (vehicle_id, occurred_at DESC);
CREATE INDEX IF NOT EXISTS idx_history_correlation ON history_events (correlation_id);
CREATE INDEX IF NOT EXISTS idx_history_occurred    ON history_events (occurred_at DESC);

-- Idempotencia del consumidor de eventos.
CREATE TABLE IF NOT EXISTS processed_events (
    event_id     VARCHAR(64) PRIMARY KEY,
    event_type   VARCHAR(80) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
