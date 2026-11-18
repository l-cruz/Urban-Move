package com.urbanmove.inventory.infrastructure.adapter.out.persistence;

import com.urbanmove.inventory.domain.model.Vehicle;
import com.urbanmove.inventory.domain.port.out.VehicleRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Adaptador de salida: persistencia de activos con Spring Data JPA. */
@Component
public class JpaVehicleRepository implements VehicleRepository {

    private final SpringDataVehicleRepository jpa;

    public JpaVehicleRepository(SpringDataVehicleRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Vehicle save(Vehicle v) {
        return toDomain(jpa.save(new VehicleEntity(v.getId(), v.getType(), v.getModel(), v.getPurchaseDate(),
                v.getPurchasePrice(), v.getSupplier(), v.getHomeZoneId(), v.getAdminStatus(), v.getCreatedAt(),
                v.getRetiredAt(), v.getRetirementReason())));
    }

    @Override
    public Optional<Vehicle> findById(UUID id) {
        return jpa.findById(id).map(JpaVehicleRepository::toDomain);
    }

    @Override
    public List<Vehicle> findAll() {
        return jpa.findAll().stream().map(JpaVehicleRepository::toDomain).toList();
    }

    private static Vehicle toDomain(VehicleEntity e) {
        return Vehicle.restore(e.getId(), e.getType(), e.getModel(), e.getPurchaseDate(), e.getPurchasePrice(),
                e.getSupplier(), e.getHomeZoneId(), e.getAdminStatus(), e.getCreatedAt(), e.getRetiredAt(),
                e.getRetirementReason());
    }
}
