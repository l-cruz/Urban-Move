package com.urbanmove.inventory.domain.port.out;

import com.urbanmove.inventory.domain.model.Vehicle;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: persistencia de activos. */
public interface VehicleRepository {

    Vehicle save(Vehicle vehicle);

    Optional<Vehicle> findById(UUID id);

    List<Vehicle> findAll();
}
