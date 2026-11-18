-- ¿Qué recursos están fuera de servicio y cuánto llevan?
SELECT * FROM dm.v_maintenance_downtime WHERE still_out ORDER BY hours_out_of_service DESC;

-- Tiempo medio fuera de servicio por motivo.
SELECT reason, COUNT(*) AS episodios, ROUND(AVG(hours_out_of_service)::numeric, 2) AS horas_medias
FROM dm.v_maintenance_downtime WHERE NOT still_out GROUP BY reason;
