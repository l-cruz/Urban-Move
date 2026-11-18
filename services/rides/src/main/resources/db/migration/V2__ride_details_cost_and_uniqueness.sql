-- V2: datos que necesitan los eventos y los data marts (tipo, reserva, duración, coste) y garantías en BD:
-- un usuario no puede tener dos viajes en curso y un recurso no puede estar en dos viajes a la vez.
ALTER TABLE rides ADD COLUMN IF NOT EXISTS vehicle_type          VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN';
ALTER TABLE rides ADD COLUMN IF NOT EXISTS reservation_id        UUID;
ALTER TABLE rides ADD COLUMN IF NOT EXISTS duration_seconds      BIGINT;
ALTER TABLE rides ADD COLUMN IF NOT EXISTS cost                  NUMERIC(10, 2);
ALTER TABLE rides ADD COLUMN IF NOT EXISTS destination_validated BOOLEAN;
ALTER TABLE rides ADD COLUMN IF NOT EXISTS version               BIGINT NOT NULL DEFAULT 0;

CREATE UNIQUE INDEX IF NOT EXISTS uq_rides_active_user    ON rides (user_id)    WHERE status = 'IN_PROGRESS';
CREATE UNIQUE INDEX IF NOT EXISTS uq_rides_active_vehicle ON rides (vehicle_id) WHERE status = 'IN_PROGRESS';
