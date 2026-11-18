package com.urbanmove.rides.domain.model;

import java.util.UUID;

/** Estado actual de un recurso según availability (dueño de ese dato). */
public record VehicleSnapshot(UUID vehicleId, String vehicleType, String zoneId, String state, UUID reservedBy,
                              UUID reservationId) {

    /** Se puede iniciar un viaje si está libre, o si está reservado por el mismo usuario. */
    public boolean canBeUsedBy(UUID userId) {
        return "AVAILABLE".equals(state) || ("RESERVED".equals(state) && userId.equals(reservedBy));
    }
}
