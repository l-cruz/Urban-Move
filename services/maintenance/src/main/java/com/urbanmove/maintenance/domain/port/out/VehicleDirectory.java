package com.urbanmove.maintenance.domain.port.out;

import com.urbanmove.maintenance.domain.model.VehicleInfo;

import java.util.Optional;
import java.util.UUID;

/** Consulta a availability. Lanza DependencyUnavailableException si no responde a tiempo. */
public interface VehicleDirectory {

    Optional<VehicleInfo> find(UUID vehicleId);
}
