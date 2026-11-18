-- V2: garantía a nivel de BD de que un recurso no puede tener dos reservas activas a la vez
-- (red de seguridad ante peticiones concurrentes) + columna de versión para bloqueo optimista.
ALTER TABLE reservations ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

CREATE UNIQUE INDEX IF NOT EXISTS uq_reservations_active_vehicle
    ON reservations (vehicle_id)
    WHERE status IN ('PENDING', 'CONFIRMED');
