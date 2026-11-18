package com.urbanmove.reservations.infrastructure.adapter.in.rest;

import com.urbanmove.reservations.domain.model.Reservation;
import com.urbanmove.reservations.domain.model.ReservationStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO de respuesta para la API REST de reservas.
 */
public record ReservationResponse(
        UUID id,
        UUID userId,
        UUID vehicleId,
        String vehicleType,
        String zoneId,
        ReservationStatus status,
        Instant createdAt,
        Instant confirmedAt,
        Instant cancelledAt,
        Instant expiredAt,
        Instant fulfilledAt
) {
    public static ReservationResponse from(Reservation r) {
        return new ReservationResponse(
                r.getId(), r.getUserId(), r.getVehicleId(), r.getVehicleType(), r.getZoneId(),
                r.getStatus(), r.getCreatedAt(), r.getConfirmedAt(),
                r.getCancelledAt(), r.getExpiredAt(), r.getFulfilledAt()
        );
    }
}
