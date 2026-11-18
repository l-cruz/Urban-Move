package com.urbanmove.zones.domain.port.out;

import com.urbanmove.zones.domain.model.Zone;

import java.util.List;
import java.util.Optional;

/** Puerto de salida: persistencia de zonas. */
public interface ZoneRepository {

    Zone save(Zone zone);

    Optional<Zone> findById(String id);

    boolean existsById(String id);

    List<Zone> findAll();
}
