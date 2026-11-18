package com.urbanmove.reservations.domain.model;

import java.util.UUID;

/**
 * Vista mínima de un recurso tal como la devuelve el servicio de disponibilidad (dueño del estado operativo).
 * Reservas no guarda este estado: lo consulta en el momento de reservar.
 */
public record VehicleSnapshot(UUID vehicleId, String vehicleType, String zoneId, String state) {

    public boolean isAvailable() {
        return "AVAILABLE".equals(state);
    }
}
