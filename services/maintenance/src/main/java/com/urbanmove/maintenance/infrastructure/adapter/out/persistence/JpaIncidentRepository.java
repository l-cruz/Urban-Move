package com.urbanmove.maintenance.infrastructure.adapter.out.persistence;

import com.urbanmove.maintenance.domain.model.Incident;
import com.urbanmove.maintenance.domain.port.out.IncidentRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/** Adaptador de salida: incidencias con Spring Data JPA. */
@Component
public class JpaIncidentRepository implements IncidentRepository {

    private final SpringDataIncidentRepository jpa;

    public JpaIncidentRepository(SpringDataIncidentRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Incident save(Incident incident) {
        return jpa.save(IncidentEntity.from(incident)).toDomain();
    }

    @Override
    public List<Incident> findAll() {
        return jpa.findAll().stream().map(IncidentEntity::toDomain).toList();
    }

    @Override
    public List<Incident> findByVehicleId(UUID vehicleId) {
        return jpa.findByVehicleId(vehicleId).stream().map(IncidentEntity::toDomain).toList();
    }
}
