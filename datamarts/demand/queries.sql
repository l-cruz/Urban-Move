-- ¿Qué zonas tienen déficit o exceso ahora mismo?
SELECT * FROM dm.v_zone_status ORDER BY status, demand_attempts DESC;

-- Demanda por franja horaria y zona (últimas 24 h).
SELECT hour_start, zone_id, SUM(reservation_attempts) AS reservas, SUM(rides_started) AS viajes
FROM dm.demand_zone_hour WHERE hour_start > now() - interval '24 hours'
GROUP BY hour_start, zone_id ORDER BY hour_start, zone_id;
