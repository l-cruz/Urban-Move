-- V3: tipo de recurso (lo necesitan los data marts de demanda), estado FULFILLED (el viaje empezó: libera el
-- índice único de reserva activa) y tabla de idempotencia del consumidor de eventos.
ALTER TABLE reservations ADD COLUMN IF NOT EXISTS vehicle_type VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN';
ALTER TABLE reservations ADD COLUMN IF NOT EXISTS fulfilled_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE reservations DROP CONSTRAINT IF EXISTS reservations_status_check;
ALTER TABLE reservations ADD CONSTRAINT reservations_status_check
    CHECK (status IN ('PENDING', 'CONFIRMED', 'FULFILLED', 'CANCELLED', 'EXPIRED'));

CREATE TABLE IF NOT EXISTS processed_events (
    event_id     VARCHAR(64) PRIMARY KEY,
    event_type   VARCHAR(80) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
