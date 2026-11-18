-- Data mart DEMANDA: intentos de reserva y viajes iniciados por zona, hora y tipo de recurso.
CREATE SCHEMA IF NOT EXISTS dm;

CREATE TABLE IF NOT EXISTS dm.demand_zone_hour (
    hour_start           TIMESTAMPTZ NOT NULL,
    zone_id              VARCHAR(50) NOT NULL,
    vehicle_type         VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN',
    reservation_attempts BIGINT      NOT NULL DEFAULT 0,
    rides_started        BIGINT      NOT NULL DEFAULT 0,
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (hour_start, zone_id, vehicle_type)
);

-- Estado de cada zona: cruza demanda reciente (hora actual y anterior) con disponibilidad actual (mart de flota).
-- Regla del enunciado: DEFICIT si hay menos de 3 recursos disponibles y más de 10 intentos.
-- SURPLUS si hay más de 6 disponibles (candidata a ceder recursos).
CREATE OR REPLACE VIEW dm.v_zone_status AS
WITH demand AS (
    SELECT zone_id, SUM(reservation_attempts + rides_started) AS attempts
    FROM dm.demand_zone_hour
    WHERE hour_start >= date_trunc('hour', now() - interval '1 hour')
    GROUP BY zone_id
), fleet AS (
    SELECT zone_id, COUNT(*) FILTER (WHERE state = 'AVAILABLE') AS available
    FROM dm.fleet_vehicle_state
    GROUP BY zone_id
)
SELECT COALESCE(f.zone_id, d.zone_id)         AS zone_id,
       COALESCE(f.available, 0)::int           AS available,
       COALESCE(d.attempts, 0)::int            AS demand_attempts,
       CASE
           WHEN COALESCE(f.available, 0) < 3 AND COALESCE(d.attempts, 0) > 10 THEN 'DEFICIT'
           WHEN COALESCE(f.available, 0) > 6 THEN 'SURPLUS'
           ELSE 'BALANCED'
       END                                     AS status
FROM fleet f
FULL JOIN demand d ON d.zone_id = f.zone_id;
