package com.urbanmove.maintenance.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Incidencia reportada por un usuario o por mantenimiento (averías, vandalismo, bloqueos, desaparecidos).
 * Incidencias está fusionado en maintenance (servicio de bajo riesgo; justificado en docs/data-ownership.md).
 */
public record Incident(UUID id, UUID vehicleId, IncidentType type, String description, String reportedBy,
                       String reporterRole, UUID maintenanceOrderId, Instant createdAt) {

    public static Incident report(UUID vehicleId, IncidentType type, String description, String reportedBy,
                                  String reporterRole) {
        if (vehicleId == null || type == null) {
            throw new IllegalArgumentException("Recurso y tipo de incidencia son obligatorios");
        }
        return new Incident(UUID.randomUUID(), vehicleId, type, description, reportedBy, reporterRole, null,
                Instant.now());
    }

    public Incident linkedTo(UUID orderId) {
        return new Incident(id, vehicleId, type, description, reportedBy, reporterRole, orderId, createdAt);
    }

    public enum IncidentType {
        FAULT, VANDALISM, BLOCKED, MISSING, OTHER;

        /** Estas incidencias exigen retirar y reparar el recurso. */
        public boolean requiresRepair() {
            return this == FAULT || this == VANDALISM || this == BLOCKED;
        }
    }
}
