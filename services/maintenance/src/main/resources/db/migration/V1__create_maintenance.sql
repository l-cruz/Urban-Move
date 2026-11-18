-- Órdenes de mantenimiento.
CREATE TABLE IF NOT EXISTS maintenance_orders (
    id           UUID         PRIMARY KEY,
    vehicle_id   UUID         NOT NULL,
    vehicle_type VARCHAR(20)  NOT NULL,
    zone_id      VARCHAR(50)  NOT NULL,
    order_type   VARCHAR(20)  NOT NULL CHECK (order_type IN ('RECHARGE', 'REPAIR', 'REVIEW')),
    reason       VARCHAR(100),
    source       VARCHAR(20)  NOT NULL CHECK (source IN ('SYSTEM', 'STAFF', 'INCIDENT')),
    status       VARCHAR(20)  NOT NULL CHECK (status IN ('OPEN', 'WITHDRAWN', 'IN_PROGRESS', 'READY_FOR_SERVICE',
                                                         'COMPLETED', 'CANCELLED')),
    assigned_to  VARCHAR(100),
    notes        VARCHAR(1000),
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    withdrawn_at TIMESTAMP WITH TIME ZONE,
    started_at   TIMESTAMP WITH TIME ZONE,
    ready_at     TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    version      BIGINT       NOT NULL DEFAULT 0
);

-- Como mucho una orden abierta por recurso: la Lambda y el evento de telemetría pueden pedir la misma orden a la
-- vez; la base de datos garantiza que solo se crea una.
CREATE UNIQUE INDEX IF NOT EXISTS uq_maintenance_open_order
    ON maintenance_orders (vehicle_id) WHERE status NOT IN ('COMPLETED', 'CANCELLED');
CREATE INDEX IF NOT EXISTS idx_maintenance_status ON maintenance_orders (status);

-- Incidencias (servicio de incidencias fusionado en maintenance).
CREATE TABLE IF NOT EXISTS incidents (
    id                   UUID          PRIMARY KEY,
    vehicle_id           UUID          NOT NULL,
    incident_type        VARCHAR(20)   NOT NULL CHECK (incident_type IN ('FAULT', 'VANDALISM', 'BLOCKED', 'MISSING',
                                                                        'OTHER')),
    description          VARCHAR(1000),
    reported_by          VARCHAR(100),
    reporter_role        VARCHAR(20),
    maintenance_order_id UUID,
    created_at           TIMESTAMP WITH TIME ZONE NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_incidents_vehicle ON incidents (vehicle_id);

-- Idempotencia del consumidor de eventos.
CREATE TABLE IF NOT EXISTS processed_events (
    event_id     VARCHAR(64) PRIMARY KEY,
    event_type   VARCHAR(80) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
