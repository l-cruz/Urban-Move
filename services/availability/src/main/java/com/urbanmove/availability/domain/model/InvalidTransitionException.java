package com.urbanmove.availability.domain.model;

import java.util.UUID;

/** Transición de estado no permitida por la máquina de estados. */
public class InvalidTransitionException extends IllegalStateException {

    public InvalidTransitionException(UUID vehicleId, VehicleState from, String action) {
        super("Transición no permitida para " + vehicleId + ": '" + action + "' desde " + from);
    }

    public InvalidTransitionException(String message) {
        super(message);
    }
}
