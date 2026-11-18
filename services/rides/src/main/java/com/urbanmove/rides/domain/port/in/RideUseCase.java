package com.urbanmove.rides.domain.port.in;

import com.urbanmove.rides.domain.model.Ride;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de entrada: casos de uso de viajes. */
public interface RideUseCase {

    /** Inicia un viaje sobre un recurso disponible o reservado por el propio usuario. */
    Ride startRide(UUID userId, UUID vehicleId);

    /** Finaliza el viaje en la zona de destino (debe permitir aparcar). */
    Ride finishRide(UUID rideId, UUID userId, String destinationZoneId);

    Ride getRide(UUID rideId);

    List<Ride> getUserRides(UUID userId);

    Optional<Ride> getActiveRide(UUID userId);
}
