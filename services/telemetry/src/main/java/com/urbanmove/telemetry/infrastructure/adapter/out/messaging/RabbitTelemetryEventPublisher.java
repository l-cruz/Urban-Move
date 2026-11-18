package com.urbanmove.telemetry.infrastructure.adapter.out.messaging;

import com.urbanmove.common.messaging.DomainEventPublisher;
import com.urbanmove.telemetry.domain.model.VehicleTelemetry;
import com.urbanmove.telemetry.domain.port.out.TelemetryEventPublisher;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** Publica VehicleBatteryLow (availability, maintenance, history) y VehicleFaultDetected (maintenance, history). */
@Component
public class RabbitTelemetryEventPublisher implements TelemetryEventPublisher {

    private final DomainEventPublisher publisher;

    public RabbitTelemetryEventPublisher(DomainEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void batteryLow(VehicleTelemetry t) {
        publisher.publish("VehicleBatteryLow", payload(t), t.getVehicleId().toString());
    }

    @Override
    public void faultDetected(VehicleTelemetry t) {
        publisher.publish("VehicleFaultDetected", payload(t), t.getVehicleId().toString());
    }

    private static Map<String, Object> payload(VehicleTelemetry t) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("vehicleId", t.getVehicleId().toString());
        payload.put("vehicleType", t.getVehicleType());
        payload.put("zoneId", t.getZoneId());
        payload.put("batteryLevel", t.getBatteryLevel());
        payload.put("usesSinceReview", t.getUsesSinceReview());
        payload.put("hasFault", t.isHasFault());
        return payload;
    }
}
