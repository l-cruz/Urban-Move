package com.urbanmove.reservations.domain.exception;

import java.util.UUID;

/** El recurso ya tiene una reserva activa (PENDING o CONFIRMED) de cualquier usuario. */
public class VehicleAlreadyReservedException extends RuntimeException {

    public VehicleAlreadyReservedException(UUID vehicleId) {
        super("El vehículo " + vehicleId + " ya tiene una reserva activa.");
    }
}
