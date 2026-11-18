package com.urbanmove.telemetry.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Lectura almacenada en el histórico de telemetría (evidencia de lo que reportó cada recurso). */
public record ReadingRecord(UUID vehicleId, int batteryLevel, Double latitude, Double longitude, String zoneId,
                            Double kmDelta, Boolean hasFault, Instant recordedAt) { }
