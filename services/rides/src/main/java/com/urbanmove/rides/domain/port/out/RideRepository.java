package com.urbanmove.rides.domain.port.out;

import com.urbanmove.rides.domain.model.Ride;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: persistencia de viajes. */
public interface RideRepository {

    /**
     * Guarda el viaje. Lanza IllegalStateException si la base de datos detecta otro viaje en curso del mismo
     * usuario o del mismo recurso (índices únicos parciales, red de seguridad ante peticiones simultáneas).
     */
    Ride save(Ride ride);

    Optional<Ride> findById(UUID id);

    List<Ride> findByUserId(UUID userId);

    Optional<Ride> findInProgressByUserId(UUID userId);
}
