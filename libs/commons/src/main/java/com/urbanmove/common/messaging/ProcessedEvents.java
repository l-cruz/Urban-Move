package com.urbanmove.common.messaging;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Registro de eventos ya procesados (tabla {@code processed_events} en la base de datos de cada consumidor).
 * Garantiza idempotencia con entrega "al menos una vez": un evento repetido se detecta por su eventId.
 *
 * <p>La tabla la crea la migración Flyway de cada servicio consumidor:
 * <pre>
 * CREATE TABLE processed_events (event_id VARCHAR(64) PRIMARY KEY, event_type VARCHAR(80) NOT NULL,
 *                                processed_at TIMESTAMPTZ NOT NULL DEFAULT now());
 * </pre>
 */
public class ProcessedEvents {

    private final JdbcTemplate jdbc;

    public ProcessedEvents(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** true si es la primera vez que se ve el evento (y queda registrado en la transacción actual). */
    public boolean markIfFirst(String eventId, String eventType) {
        int inserted = jdbc.update("INSERT INTO processed_events(event_id, event_type, processed_at) "
                + "VALUES (?, ?, now()) ON CONFLICT (event_id) DO NOTHING", eventId, eventType);
        return inserted == 1;
    }
}
