-- Data mart FLOTA: estado actual de cada recurso (último evento gana) y vista por zona.
CREATE SCHEMA IF NOT EXISTS dm;

CREATE TABLE IF NOT EXISTS dm.fleet_vehicle_state (
    vehicle_id    VARCHAR(64) PRIMARY KEY,
    vehicle_type  VARCHAR(20)  NOT NULL DEFAULT 'UNKNOWN',
    zone_id       VARCHAR(50)  NOT NULL DEFAULT 'UNKNOWN',
    state         VARCHAR(20)  NOT NULL CHECK (state IN
                  ('AVAILABLE','RESERVED','IN_USE','LOW_BATTERY','WITHDRAWN','CHARGING','REPAIRING',
                   'READY_FOR_SERVICE','RETIRED')),
    updated_at    TIMESTAMPTZ  NOT NULL,
    last_event_id VARCHAR(64)
);
CREATE INDEX IF NOT EXISTS idx_fleet_zone_state ON dm.fleet_vehicle_state (zone_id, state);

-- Recursos por zona, tipo y estado (alimenta el dashboard).
CREATE OR REPLACE VIEW dm.v_fleet_zone_status AS
SELECT zone_id, vehicle_type, state, COUNT(*) AS vehicles
FROM dm.fleet_vehicle_state
GROUP BY zone_id, vehicle_type, state;
