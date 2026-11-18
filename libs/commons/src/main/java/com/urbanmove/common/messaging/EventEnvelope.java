package com.urbanmove.common.messaging;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

/**
 * Sobre común de todos los eventos de dominio (contrato en docs/events/envelope.schema.json).
 *
 * @param eventId       UUID único; clave de idempotencia en los consumidores y en el Data Lake
 * @param eventType     p. ej. VehicleReserved
 * @param schemaVersion versión del esquema del payload
 * @param source        servicio productor
 * @param correlationId une todos los eventos y logs de un mismo flujo
 * @param timestamp     instante del hecho, ISO-8601 UTC
 * @param payload       datos propios del evento
 */
public record EventEnvelope(
        String eventId,
        String eventType,
        String schemaVersion,
        String source,
        String correlationId,
        String timestamp,
        Map<String, Object> payload
) {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    /** Lee un evento del cuerpo JSON de un mensaje. Lanza IllegalArgumentException si no cumple el sobre. */
    public static EventEnvelope parse(byte[] body) {
        EventEnvelope event;
        try {
            event = MAPPER.readValue(body, EventEnvelope.class);
        } catch (IOException e) {
            throw new IllegalArgumentException("El mensaje no es un evento JSON válido", e);
        }
        if (isBlank(event.eventId()) || isBlank(event.eventType())) {
            throw new IllegalArgumentException("Evento sin eventId o eventType");
        }
        return event;
    }

    /** Valor de texto del payload o null si no existe. */
    public String text(String field) {
        Object value = payload == null ? null : payload.get(field);
        return value == null ? null : value.toString();
    }

    /** Valor de texto obligatorio: si falta, el evento no se puede procesar. */
    public String require(String field) {
        String value = text(field);
        if (isBlank(value)) {
            throw new IllegalArgumentException("El evento " + eventType + " no trae el campo obligatorio " + field);
        }
        return value;
    }

    public UUID uuid(String field) {
        String value = text(field);
        return isBlank(value) ? null : UUID.fromString(value);
    }

    public Integer integer(String field) {
        Object value = payload == null ? null : payload.get(field);
        if (value instanceof Number number) {
            return number.intValue();
        }
        return value == null ? null : Integer.valueOf(value.toString());
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
