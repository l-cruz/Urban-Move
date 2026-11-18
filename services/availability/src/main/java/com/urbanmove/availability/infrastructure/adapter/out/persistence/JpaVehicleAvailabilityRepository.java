package com.urbanmove.availability.infrastructure.adapter.out.persistence;

import com.urbanmove.availability.domain.model.StateCount;
import com.urbanmove.availability.domain.model.VehicleAvailability;
import com.urbanmove.availability.domain.model.VehicleState;
import com.urbanmove.availability.domain.port.out.VehicleAvailabilityRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Adaptador de salida: implementa el puerto de persistencia con Spring Data JPA. */
@Component
public class JpaVehicleAvailabilityRepository implements VehicleAvailabilityRepository {

    private final SpringDataVehicleAvailabilityRepository jpa;

    public JpaVehicleAvailabilityRepository(SpringDataVehicleAvailabilityRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public VehicleAvailability save(VehicleAvailability v) {
        // Se carga la entidad existente para conservar su @Version (bloqueo optimista).
        VehicleAvailabilityEntity entity = jpa.findById(v.getVehicleId())
                .orElseGet(() -> new VehicleAvailabilityEntity(v.getVehicleId(), v.getVehicleType()));
        entity.setZoneId(v.getZoneId());
        entity.setState(v.getState());
        entity.setReservedBy(v.getReservedBy());
        entity.setReservationId(v.getReservationId());
        entity.setUpdatedAt(v.getUpdatedAt());
        return toDomain(jpa.save(entity));
    }

    @Override
    public Optional<VehicleAvailability> findById(UUID vehicleId) {
        return jpa.findById(vehicleId).map(JpaVehicleAvailabilityRepository::toDomain);
    }

    @Override
    public boolean existsById(UUID vehicleId) {
        return jpa.existsById(vehicleId);
    }

    @Override
    public List<VehicleAvailability> findAll() {
        return jpa.findAll().stream().map(JpaVehicleAvailabilityRepository::toDomain).toList();
    }

    @Override
    public List<VehicleAvailability> findByZoneId(String zoneId) {
        return jpa.findByZoneId(zoneId).stream().map(JpaVehicleAvailabilityRepository::toDomain).toList();
    }

    @Override
    public List<StateCount> countByZoneTypeAndState() {
        return jpa.countGrouped().stream()
                .map(row -> new StateCount((String) row[0], (String) row[1], (VehicleState) row[2],
                        ((Number) row[3]).longValue()))
                .toList();
    }

    @Override
    public long countByState(VehicleState state) {
        return jpa.countByState(state);
    }

    private static VehicleAvailability toDomain(VehicleAvailabilityEntity e) {
        return VehicleAvailability.restore(e.getVehicleId(), e.getVehicleType(), e.getZoneId(), e.getState(),
                e.getReservedBy(), e.getReservationId(), e.getUpdatedAt());
    }
}
