package com.urbanmove.maintenance.domain.model;

/** Lo que mantenimiento necesita saber de un recurso (lo consulta en availability). */
public record VehicleInfo(String vehicleType, String zoneId, String state) {

    public static final String UNKNOWN = "UNKNOWN";

    public static VehicleInfo unknown() {
        return new VehicleInfo(UNKNOWN, UNKNOWN, UNKNOWN);
    }

    /** Solo se puede retirar un recurso que está en la calle y no se está usando. */
    public boolean canBeWithdrawn() {
        return "AVAILABLE".equals(state) || "LOW_BATTERY".equals(state);
    }
}
