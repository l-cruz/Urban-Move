package com.urbanmove.maintenance.domain.port.out;

import com.urbanmove.maintenance.domain.model.Incident;

import java.util.List;
import java.util.UUID;

/** Puerto de salida: persistencia de incidencias. */
public interface IncidentRepository {

    Incident save(Incident incident);

    List<Incident> findAll();

    List<Incident> findByVehicleId(UUID vehicleId);
}
