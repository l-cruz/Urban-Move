package com.urbanmove.maintenance.domain.port.in;

import com.urbanmove.maintenance.domain.model.Incident;
import com.urbanmove.maintenance.domain.model.MaintenanceOrder;
import com.urbanmove.maintenance.domain.model.OrderStatus;
import com.urbanmove.maintenance.domain.model.OrderType;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Puerto de entrada: órdenes de mantenimiento e incidencias. */
public interface MaintenanceUseCase {

    /**
     * Orden pedida por el sistema (Lambda o evento de telemetría). Idempotente: si el recurso ya tiene una orden
     * abierta se devuelve esa y {@code created=false}.
     */
    RequestResult requestOrder(UUID vehicleId, String reason);

    /** Orden creada a mano por el personal. 409 si el recurso ya tiene una orden abierta. */
    MaintenanceOrder createOrder(UUID vehicleId, OrderType type, String reason, String assignedTo);

    MaintenanceOrder assign(UUID orderId, String staff);

    MaintenanceOrder withdraw(UUID orderId);

    MaintenanceOrder startTask(UUID orderId);

    MaintenanceOrder completeTask(UUID orderId, String notes);

    MaintenanceOrder returnToService(UUID orderId, String zoneId);

    MaintenanceOrder cancel(UUID orderId);

    MaintenanceOrder get(UUID orderId);

    List<MaintenanceOrder> list(OrderStatus status, UUID vehicleId);

    Map<OrderStatus, Long> stats();

    Incident reportIncident(UUID vehicleId, Incident.IncidentType type, String description, String reportedBy,
                            String reporterRole);

    List<Incident> incidents(UUID vehicleId);

    record RequestResult(MaintenanceOrder order, boolean created) { }
}
