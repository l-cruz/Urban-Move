package com.urbanmove.rides.domain.port.out;

import com.urbanmove.rides.domain.model.VehicleSnapshot;

import java.util.Optional;
import java.util.UUID;

/** Consulta síncrona a availability. Lanza DependencyUnavailableException si no responde a tiempo. */
public interface VehicleAvailabilityQuery {

    Optional<VehicleSnapshot> find(UUID vehicleId);
}
