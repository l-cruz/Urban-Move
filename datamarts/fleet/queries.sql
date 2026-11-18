-- ¿Cuántos recursos hay disponibles, en uso, cargando o reparando por zona?
SELECT zone_id, state, SUM(vehicles) AS vehicles FROM dm.v_fleet_zone_status GROUP BY zone_id, state ORDER BY zone_id, state;
