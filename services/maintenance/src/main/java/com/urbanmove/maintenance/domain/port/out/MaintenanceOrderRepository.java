package com.urbanmove.maintenance.domain.port.out;

import com.urbanmove.maintenance.domain.model.MaintenanceOrder;
import com.urbanmove.maintenance.domain.model.OrderStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: persistencia de órdenes de mantenimiento. */
public interface MaintenanceOrderRepository {

    /** Lanza IllegalStateException si ya existe otra orden abierta para el recurso (índice único parcial). */
    MaintenanceOrder save(MaintenanceOrder order);

    Optional<MaintenanceOrder> findById(UUID id);

    Optional<MaintenanceOrder> findOpenByVehicleId(UUID vehicleId);

    List<MaintenanceOrder> findAll();

    long countByStatus(OrderStatus status);
}
