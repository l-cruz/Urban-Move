package com.urbanmove.zones.infrastructure.adapter.out.persistence;

import com.urbanmove.zones.domain.model.Zone;
import com.urbanmove.zones.domain.port.out.ZoneRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/** Adaptador de salida: persistencia de zonas con Spring Data JPA. */
@Component
public class JpaZoneRepository implements ZoneRepository {

    private final SpringDataZoneRepository jpa;

    public JpaZoneRepository(SpringDataZoneRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Zone save(Zone z) {
        return toDomain(jpa.save(new ZoneEntity(z.id(), z.name(), z.district(), z.latitude(), z.longitude(),
                z.radiusMeters(), z.parkingAllowed(), z.maxCapacity(), z.restrictions(), z.active())));
    }

    @Override
    public Optional<Zone> findById(String id) {
        return jpa.findById(id).map(JpaZoneRepository::toDomain);
    }

    @Override
    public boolean existsById(String id) {
        return jpa.existsById(id);
    }

    @Override
    public List<Zone> findAll() {
        return jpa.findAll().stream().map(JpaZoneRepository::toDomain).toList();
    }

    private static Zone toDomain(ZoneEntity e) {
        return new Zone(e.getId(), e.getName(), e.getDistrict(), e.getLatitude(), e.getLongitude(),
                e.getRadiusMeters(), e.isParkingAllowed(), e.getMaxCapacity(), e.getRestrictions(), e.isActive());
    }
}
