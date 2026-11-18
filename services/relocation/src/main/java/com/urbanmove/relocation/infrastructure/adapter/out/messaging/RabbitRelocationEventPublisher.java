package com.urbanmove.relocation.infrastructure.adapter.out.messaging;

import com.urbanmove.common.messaging.DomainEventPublisher;
import com.urbanmove.relocation.domain.model.RelocationOrder;
import com.urbanmove.relocation.domain.port.out.RelocationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Eventos de recolocación. DemandHotspotDetected se publica aquí porque la detección ocurre en una Lambda (que
 * no está conectada a RabbitMQ): este servicio es quien la convierte en hecho de dominio del sistema.
 */
@Component
public class RabbitRelocationEventPublisher implements RelocationEventPublisher {

    private final DomainEventPublisher publisher;

    public RabbitRelocationEventPublisher(DomainEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void hotspotDetected(String zoneId, String surplusZoneId, String reason) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("zoneId", zoneId);
        p.put("surplusZoneId", surplusZoneId);
        p.put("reason", reason);
        publisher.publish("DemandHotspotDetected", p, null);
    }

    @Override
    public void orderCreated(RelocationOrder o) {
        Map<String, Object> p = base(o);
        p.put("vehiclesToMove", o.getVehiclesToMove());
        p.put("reason", o.getReason());
        p.put("origin", o.getOrigin().name());
        publisher.publish("RelocationOrderCreated", p, o.getId().toString());
    }

    @Override
    public void statusChanged(RelocationOrder o) {
        Map<String, Object> p = base(o);
        p.put("status", o.getStatus().name());
        p.put("assignedTo", o.getAssignedTo());
        publisher.publish("RelocationOrderStatusChanged", p, o.getId().toString());
    }

    @Override
    public void orderCompleted(RelocationOrder o, List<UUID> movedVehicleIds) {
        Map<String, Object> p = base(o);
        p.put("vehiclesMoved", o.getVehiclesMoved());
        p.put("vehicleIds", movedVehicleIds.stream().map(UUID::toString).toList());
        p.put("completedAt", o.getCompletedAt().toString());
        p.put("delaySeconds", o.delaySeconds());
        p.put("assignedTo", o.getAssignedTo());
        publisher.publish("RelocationOrderCompleted", p, o.getId().toString());
    }

    private static Map<String, Object> base(RelocationOrder o) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("orderId", o.getId().toString());
        p.put("sourceZoneId", o.getSourceZoneId());
        p.put("targetZoneId", o.getTargetZoneId());
        return p;
    }
}
