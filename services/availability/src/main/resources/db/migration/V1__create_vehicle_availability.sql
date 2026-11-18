-- Estado operativo de cada recurso. Lo mantiene availability a partir de eventos de dominio.
CREATE TABLE IF NOT EXISTS vehicle_availability (
    vehicle_id     UUID        PRIMARY KEY,
    vehicle_type   VARCHAR(20) NOT NULL,
    zone_id        VARCHAR(50) NOT NULL,
    state          VARCHAR(20) NOT NULL CHECK (state IN ('AVAILABLE', 'RESERVED', 'IN_USE', 'LOW_BATTERY',
                   'WITHDRAWN', 'CHARGING', 'REPAIRING', 'READY_FOR_SERVICE', 'RETIRED')),
    reserved_by    UUID,
    reservation_id UUID,
    updated_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    version        BIGINT      NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_availability_zone_state ON vehicle_availability (zone_id, state);
CREATE INDEX IF NOT EXISTS idx_availability_state ON vehicle_availability (state);

-- Idempotencia del consumidor de eventos (urbanmove-commons: ProcessedEvents).
CREATE TABLE IF NOT EXISTS processed_events (
    event_id     VARCHAR(64) PRIMARY KEY,
    event_type   VARCHAR(80) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
