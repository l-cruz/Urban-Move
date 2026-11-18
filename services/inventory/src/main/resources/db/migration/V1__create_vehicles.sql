-- Activos de la flota (inventario + adquisiciones). Estado administrativo, no operativo.
CREATE TABLE IF NOT EXISTS vehicles (
    id                UUID          PRIMARY KEY,
    vehicle_type      VARCHAR(20)   NOT NULL CHECK (vehicle_type IN ('BIKE', 'SCOOTER')),
    model             VARCHAR(100)  NOT NULL,
    purchase_date     DATE          NOT NULL,
    purchase_price    NUMERIC(10, 2),
    supplier          VARCHAR(100),
    home_zone_id      VARCHAR(50)   NOT NULL,
    admin_status      VARCHAR(20)   NOT NULL CHECK (admin_status IN ('ACTIVE', 'RETIRED')),
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    retired_at        TIMESTAMP WITH TIME ZONE,
    retirement_reason VARCHAR(200)
);

CREATE INDEX IF NOT EXISTS idx_vehicles_type_status ON vehicles (vehicle_type, admin_status);
