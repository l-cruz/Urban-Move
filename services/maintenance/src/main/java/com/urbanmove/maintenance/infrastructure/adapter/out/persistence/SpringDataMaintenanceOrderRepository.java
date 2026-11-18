package com.urbanmove.maintenance.infrastructure.adapter.out.persistence;

import com.urbanmove.maintenance.domain.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

interface SpringDataMaintenanceOrderRepository extends JpaRepository<MaintenanceOrderEntity, UUID> {

    Optional<MaintenanceOrderEntity> findFirstByVehicleIdAndStatusNotIn(UUID vehicleId,
                                                                        Collection<OrderStatus> closed);

    long countByStatus(OrderStatus status);
}
