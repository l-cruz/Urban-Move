package com.urbanmove.maintenance.infrastructure.adapter.in.messaging;

import com.urbanmove.common.messaging.EventConsumer;
import com.urbanmove.common.messaging.EventQueues;
import com.urbanmove.maintenance.domain.port.in.MaintenanceUseCase;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Detección de mantenimiento por eventos: batería baja y avería generan una orden. Es la vía garantizada (cola
 * durable + DLQ); la Lambda maintenance-detection es la otra vía y ambas son idempotentes por recurso.
 */
@Configuration
public class TelemetryEventsListener {

    static final String QUEUE = "maintenance.events";

    private final EventConsumer consumer;
    private final MaintenanceUseCase useCase;

    public TelemetryEventsListener(EventConsumer consumer, MaintenanceUseCase useCase) {
        this.consumer = consumer;
        this.useCase = useCase;
    }

    @Bean
    Declarables maintenanceQueue() {
        return EventQueues.consumerQueue(QUEUE, "telemetry.VehicleBatteryLow", "telemetry.VehicleFaultDetected");
    }

    @RabbitListener(queues = QUEUE)
    public void onEvent(Message message) {
        consumer.handle(message, e -> {
            switch (e.eventType()) {
                case "VehicleBatteryLow" -> useCase.requestOrder(e.uuid("vehicleId"), "LOW_BATTERY");
                case "VehicleFaultDetected" -> useCase.requestOrder(e.uuid("vehicleId"), "FAULT_DETECTED");
                default -> { /* sin efecto */ }
            }
        });
    }
}
