-- Data mart MANTENIMIENTO: episodios de retirada/reincorporación y tiempo fuera de servicio.
CREATE SCHEMA IF NOT EXISTS dm;

CREATE TABLE IF NOT EXISTS dm.maintenance_episode (
    vehicle_id   VARCHAR(64) NOT NULL,
    withdrawn_at TIMESTAMPTZ NOT NULL,
    returned_at  TIMESTAMPTZ,
    zone_id      VARCHAR(50),
    reason       VARCHAR(40),
    PRIMARY KEY (vehicle_id, withdrawn_at)
);

CREATE OR REPLACE VIEW dm.v_maintenance_downtime AS
SELECT vehicle_id, reason, withdrawn_at, returned_at,
       EXTRACT(EPOCH FROM (COALESCE(returned_at, now()) - withdrawn_at)) / 3600 AS hours_out_of_service,
       returned_at IS NULL AS still_out
FROM dm.maintenance_episode;
