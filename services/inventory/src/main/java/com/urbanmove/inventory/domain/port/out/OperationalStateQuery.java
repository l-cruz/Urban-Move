package com.urbanmove.inventory.domain.port.out;

import java.util.Optional;
import java.util.UUID;

/**
 * Consulta el estado operativo actual en availability (p. ej. IN_USE). Vacío si availability aún no conoce el
 * recurso; DependencyUnavailableException si no responde.
 */
public interface OperationalStateQuery {

    Optional<String> stateOf(UUID vehicleId);
}
