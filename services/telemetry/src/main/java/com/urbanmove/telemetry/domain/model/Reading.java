package com.urbanmove.telemetry.domain.model;

/** Lectura enviada (o simulada) por un recurso. Solo la batería es obligatoria. */
public record Reading(Integer batteryLevel, Double latitude, Double longitude, String zoneId, Double kmDelta,
                      Boolean hasFault) {

    public void validate() {
        if (batteryLevel == null || batteryLevel < 0 || batteryLevel > 100) {
            throw new IllegalArgumentException("batteryLevel debe estar entre 0 y 100");
        }
        if (kmDelta != null && kmDelta < 0) {
            throw new IllegalArgumentException("kmDelta no puede ser negativo");
        }
    }
}
