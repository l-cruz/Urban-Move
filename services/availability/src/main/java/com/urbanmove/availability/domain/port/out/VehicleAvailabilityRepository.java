package com.urbanmove.availability.domain.port.out;

import com.urbanmove.availability.domain.model.StateCount;
import com.urbanmove.availability.domain.model.VehicleAvailability;
import com.urbanmove.availability.domain.model.VehicleState;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: persistencia del estado operativo. */
public interface VehicleAvailabilityRepository {

    VehicleAvailability save(VehicleAvailability vehicle);

    Optional<VehicleAvailability> findById(UUID vehicleId);

    boolean existsById(UUID vehicleId);

    List<VehicleAvailability> findAll();

    List<VehicleAvailability> findByZoneId(String zoneId);

    List<StateCount> countByZoneTypeAndState();

    long countByState(VehicleState state);
}
