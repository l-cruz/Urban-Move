package com.urbanmove.reservations.domain.port.out;

import com.urbanmove.reservations.domain.model.VehicleSnapshot;

import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de salida: consulta síncrona al servicio de disponibilidad.
 * Vacío si el recurso no existe; lanza DependencyUnavailableException si el servicio no responde a tiempo.
 */
public interface VehicleAvailabilityQuery {

    Optional<VehicleSnapshot> find(UUID vehicleId);
}
