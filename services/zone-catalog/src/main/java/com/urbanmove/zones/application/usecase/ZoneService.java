package com.urbanmove.zones.application.usecase;

import com.urbanmove.zones.domain.model.Zone;
import com.urbanmove.zones.domain.port.in.ZoneUseCase;
import com.urbanmove.zones.domain.port.out.ZoneRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;

/** Casos de uso del catálogo de zonas. */
@Service
@Transactional
public class ZoneService implements ZoneUseCase {

    private final ZoneRepository repository;

    public ZoneService(ZoneRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Zone> list(boolean includeInactive) {
        return repository.findAll().stream()
                .filter(z -> includeInactive || z.active())
                .sorted(Comparator.comparing(Zone::id))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Zone get(String zoneId) {
        return repository.findById(zoneId).orElseThrow(() -> new NoSuchElementException("Zona no encontrada: "
                + zoneId));
    }

    @Override
    public Zone create(Zone zone) {
        if (repository.existsById(zone.id())) {
            throw new IllegalStateException("Ya existe la zona " + zone.id());
        }
        return repository.save(zone);
    }

    @Override
    public Zone update(String zoneId, Zone zone) {
        if (!zoneId.equals(zone.id())) {
            throw new IllegalArgumentException("El código de la URL y el del cuerpo no coinciden");
        }
        get(zoneId);
        return repository.save(zone);
    }

    @Override
    @Transactional(readOnly = true)
    public Zone.ParkingDecision checkParking(String zoneId) {
        return get(zoneId).parkingDecision();
    }
}
