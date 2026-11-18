package com.urbanmove.maintenance.infrastructure.adapter.out.persistence;

import com.urbanmove.maintenance.domain.model.MaintenanceOrder;
import com.urbanmove.maintenance.domain.model.OrderStatus;
import com.urbanmove.maintenance.domain.port.out.MaintenanceOrderRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Adaptador de salida: órdenes de mantenimiento con Spring Data JPA. */
@Component
public class JpaMaintenanceOrderRepository implements MaintenanceOrderRepository {

    private static final List<OrderStatus> CLOSED = List.of(OrderStatus.COMPLETED, OrderStatus.CANCELLED);

    private final SpringDataMaintenanceOrderRepository jpa;

    public JpaMaintenanceOrderRepository(SpringDataMaintenanceOrderRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public MaintenanceOrder save(MaintenanceOrder o) {
        MaintenanceOrderEntity e = jpa.findById(o.getId()).orElseGet(() -> new MaintenanceOrderEntity(o.getId(),
                o.getVehicleId(), o.getType(), o.getSource(), o.getCreatedAt()));
        e.setVehicleType(o.getVehicleType());
        e.setZoneId(o.getZoneId());
        e.setReason(o.getReason());
        e.setStatus(o.getStatus());
        e.setAssignedTo(o.getAssignedTo());
        e.setNotes(o.getNotes());
        e.setWithdrawnAt(o.getWithdrawnAt());
        e.setStartedAt(o.getStartedAt());
        e.setReadyAt(o.getReadyAt());
        e.setCompletedAt(o.getCompletedAt());
        try {
            return toDomain(jpa.saveAndFlush(e));
        } catch (DataIntegrityViolationException ex) {
            // uq_maintenance_open_order: ya hay otra orden abierta para el recurso.
            throw new IllegalStateException("El recurso " + o.getVehicleId() + " ya tiene una orden abierta");
        }
    }

    @Override
    public Optional<MaintenanceOrder> findById(UUID id) {
        return jpa.findById(id).map(JpaMaintenanceOrderRepository::toDomain);
    }

    @Override
    public Optional<MaintenanceOrder> findOpenByVehicleId(UUID vehicleId) {
        return jpa.findFirstByVehicleIdAndStatusNotIn(vehicleId, CLOSED).map(JpaMaintenanceOrderRepository::toDomain);
    }

    @Override
    public List<MaintenanceOrder> findAll() {
        return jpa.findAll().stream().map(JpaMaintenanceOrderRepository::toDomain).toList();
    }

    @Override
    public long countByStatus(OrderStatus status) {
        return jpa.countByStatus(status);
    }

    private static MaintenanceOrder toDomain(MaintenanceOrderEntity e) {
        return MaintenanceOrder.restore(e.getId(), e.getVehicleId(), e.getVehicleType(), e.getZoneId(), e.getType(),
                e.getReason(), e.getSource(), e.getStatus(), e.getAssignedTo(), e.getNotes(), e.getCreatedAt(),
                e.getWithdrawnAt(), e.getStartedAt(), e.getReadyAt(), e.getCompletedAt());
    }
}
