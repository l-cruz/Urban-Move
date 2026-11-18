package com.urbanmove.telemetry.infrastructure.adapter.in.messaging;

import com.urbanmove.common.messaging.EventConsumer;
import com.urbanmove.common.messaging.EventEnvelope;
import com.urbanmove.common.messaging.EventQueues;
import com.urbanmove.telemetry.domain.port.in.TelemetryUseCase;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Altas de recursos, usos (un viaje terminado = un uso) y reinicio tras mantenimiento.
 * Cola durable {@code telemetry.events} + DLQ; idempotente por eventId.
 */
@Configuration
public class TelemetryEventsListener {

    static final String QUEUE = "telemetry.events";

    private final EventConsumer consumer;
    private final TelemetryUseCase useCase;

    public TelemetryEventsListener(EventConsumer consumer, TelemetryUseCase useCase) {
        this.consumer = consumer;
        this.useCase = useCase;
    }

    @Bean
    Declarables telemetryQueue() {
        return EventQueues.consumerQueue(QUEUE, "inventory.VehiclePurchased", "rides.RideFinished",
                "maintenance.VehicleReturnedToService");
    }

    @RabbitListener(queues = QUEUE)
    public void onEvent(Message message) {
        consumer.handle(message, this::apply);
    }

    void apply(EventEnvelope e) {
        switch (e.eventType()) {
            case "VehiclePurchased" -> useCase.onVehiclePurchased(e.uuid("vehicleId"), e.require("vehicleType"),
                    e.text("zoneId"));
            case "RideFinished" -> useCase.onRideFinished(e.uuid("vehicleId"), e.text("destinationZoneId"));
            case "VehicleReturnedToService" -> useCase.onReturnedToService(e.uuid("vehicleId"), e.text("orderType"));
            default -> { /* sin efecto en telemetría */ }
        }
    }
}
