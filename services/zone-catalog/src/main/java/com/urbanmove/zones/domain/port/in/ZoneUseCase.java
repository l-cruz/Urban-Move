package com.urbanmove.zones.domain.port.in;

import com.urbanmove.zones.domain.model.Zone;

import java.util.List;

/** Puerto de entrada del catálogo de zonas (servicio casi CRUD: ADR-001 permite menos puertos). */
public interface ZoneUseCase {

    List<Zone> list(boolean includeInactive);

    Zone get(String zoneId);

    Zone create(Zone zone);

    Zone update(String zoneId, Zone zone);

    Zone.ParkingDecision checkParking(String zoneId);
}
