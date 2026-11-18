package com.urbanmove.reservations.domain.exception;

import java.util.UUID;

/** El recurso existe pero no está AVAILABLE (en uso, en mantenimiento, retirado...). HTTP 409. */
public class VehicleNotAvailableException extends IllegalStateException {

    public VehicleNotAvailableException(UUID vehicleId, String state) {
        super("El vehículo " + vehicleId + " no está disponible para reservar (estado " + state + ").");
    }
}
