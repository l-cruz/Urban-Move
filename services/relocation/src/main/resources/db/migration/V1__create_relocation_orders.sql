-- Órdenes de recolocación entre zonas.
CREATE TABLE IF NOT EXISTS relocation_orders (
    id               UUID         PRIMARY KEY,
    source_zone_id   VARCHAR(50)  NOT NULL,
    target_zone_id   VARCHAR(50)  NOT NULL,
    vehicles_to_move INTEGER      NOT NULL CHECK (vehicles_to_move > 0),
    vehicles_moved   INTEGER,
    reason           VARCHAR(300),
    origin           VARCHAR(20)  NOT NULL CHECK (origin IN ('SYSTEM', 'STAFF')),
    status           VARCHAR(20)  NOT NULL CHECK (status IN ('CREATED', 'ASSIGNED', 'IN_PROGRESS', 'COMPLETED',
                                                             'CANCELLED')),
    assigned_to      VARCHAR(100),
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    assigned_at      TIMESTAMP WITH TIME ZONE,
    started_at       TIMESTAMP WITH TIME ZONE,
    completed_at     TIMESTAMP WITH TIME ZONE,
    version          BIGINT       NOT NULL DEFAULT 0
);

-- El data mart se recalcula cada 5 minutos: sin esto, una zona en déficit generaría una orden nueva en cada
-- ejecución. Como mucho una orden abierta por zona de destino.
CREATE UNIQUE INDEX IF NOT EXISTS uq_relocation_open_target
    ON relocation_orders (target_zone_id) WHERE status IN ('CREATED', 'ASSIGNED', 'IN_PROGRESS');
CREATE INDEX IF NOT EXISTS idx_relocation_status ON relocation_orders (status);
