package com.urbanmove.rides.domain.port.out;

import com.urbanmove.rides.domain.model.ParkingCheck;

/** Consulta síncrona al catálogo de zonas. Lanza DependencyUnavailableException si no responde a tiempo. */
public interface ZoneCatalogQuery {

    ParkingCheck checkParking(String zoneId);
}
