package com.urbanmove.maintenance.infrastructure.adapter.out.messaging;

import com.urbanmove.common.messaging.DomainEventPublisher;
import com.urbanmove.maintenance.domain.model.Incident;
import com.urbanmove.maintenance.domain.model.MaintenanceOrder;
import com.urbanmove.maintenance.domain.port.out.MaintenanceEventPublisher;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Eventos de mantenimiento. VehicleWithdrawnForMaintenance, VehicleMaintenanceStatusChanged y
 * VehicleReturnedToService los consume availability (cambian el estado del recurso); history y el Data Lake
 * reciben todos.
 */
@Component
public class RabbitMaintenanceEventPublisher implements MaintenanceEventPublisher {

    private final DomainEventPublisher publisher;

    public RabbitMaintenanceEventPublisher(DomainEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void orderCreated(MaintenanceOrder o) {
        Map<String, Object> p = base(o);
        p.put("source", o.getSource().name());
        p.put("assignedTo", o.getAssignedTo());
        publisher.publish("MaintenanceOrderCreated", p, o.getId().toString());
    }

    @Override
    public void vehicleWithdrawn(MaintenanceOrder o) {
        publisher.publish("VehicleWithdrawnForMaintenance", base(o), o.getId().toString());
    }

    @Override
    public void vehicleStatusChanged(MaintenanceOrder o, String state) {
        Map<String, Object> p = base(o);
        p.put("state", state);
        publisher.publish("VehicleMaintenanceStatusChanged", p, o.getId().toString());
    }

    @Override
    public void vehicleReturnedToService(MaintenanceOrder o) {
        Map<String, Object> p = base(o);
        p.put("notes", o.getNotes());
        publisher.publish("VehicleReturnedToService", p, o.getId().toString());
    }

    @Override
    public void incidentReported(Incident i) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("incidentId", i.id().toString());
        p.put("vehicleId", i.vehicleId().toString());
        p.put("type", i.type().name());
        p.put("description", i.description());
        p.put("reportedBy", i.reportedBy());
        p.put("reporterRole", i.reporterRole());
        p.put("orderId", i.maintenanceOrderId() == null ? null : i.maintenanceOrderId().toString());
        publisher.publish("IncidentReported", p, i.id().toString());
    }

    private static Map<String, Object> base(MaintenanceOrder o) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("orderId", o.getId().toString());
        p.put("vehicleId", o.getVehicleId().toString());
        p.put("vehicleType", o.getVehicleType());
        p.put("zoneId", o.getZoneId());
        p.put("orderType", o.getType().name());
        p.put("reason", o.getReason());
        return p;
    }
}
