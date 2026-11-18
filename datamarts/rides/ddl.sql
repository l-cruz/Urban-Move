-- Data mart VIAJES: viajes terminados por origen, destino, hora y tipo de recurso.
CREATE SCHEMA IF NOT EXISTS dm;

CREATE TABLE IF NOT EXISTS dm.rides_od_hour (
    hour_start             TIMESTAMPTZ NOT NULL,
    origin_zone_id         VARCHAR(50) NOT NULL,
    destination_zone_id    VARCHAR(50) NOT NULL,
    vehicle_type           VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN',
    rides                  BIGINT      NOT NULL DEFAULT 0,
    total_duration_seconds BIGINT      NOT NULL DEFAULT 0,
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (hour_start, origin_zone_id, destination_zone_id, vehicle_type)
);

-- Pares origen-destino más frecuentes y duración media.
CREATE OR REPLACE VIEW dm.v_rides_od AS
SELECT origin_zone_id, destination_zone_id,
       SUM(rides)                                                   AS rides,
       ROUND(SUM(total_duration_seconds)::numeric / NULLIF(SUM(rides), 0) / 60, 1) AS avg_duration_min
FROM dm.rides_od_hour
GROUP BY origin_zone_id, destination_zone_id;
