package com.urbanmove.inventory.infrastructure.adapter.out.messaging;

import com.urbanmove.common.messaging.DomainEventPublisher;
import com.urbanmove.inventory.domain.model.Vehicle;
import com.urbanmove.inventory.domain.port.out.InventoryEventPublisher;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** Publica VehiclePurchased (lo consumen availability, telemetry e history) y VehicleRetired. */
@Component
public class RabbitInventoryEventPublisher implements InventoryEventPublisher {

    private final DomainEventPublisher publisher;

    public RabbitInventoryEventPublisher(DomainEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void vehiclePurchased(Vehicle v) {
        Map<String, Object> payload = base(v);
        payload.put("model", v.getModel());
        payload.put("purchaseDate", v.getPurchaseDate().toString());
        payload.put("purchasePrice", v.getPurchasePrice());
        payload.put("supplier", v.getSupplier());
        publisher.publish("VehiclePurchased", payload, v.getId().toString());
    }

    @Override
    public void vehicleRetired(Vehicle v) {
        Map<String, Object> payload = base(v);
        payload.put("reason", v.getRetirementReason());
        publisher.publish("VehicleRetired", payload, v.getId().toString());
    }

    private static Map<String, Object> base(Vehicle v) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("vehicleId", v.getId().toString());
        payload.put("vehicleType", v.getType().name());
        payload.put("zoneId", v.getHomeZoneId());
        return payload;
    }
}
