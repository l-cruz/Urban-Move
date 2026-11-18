package com.urbanmove.availability.infrastructure.adapter.in.messaging;

import com.urbanmove.availability.domain.model.VehicleState;
import com.urbanmove.availability.domain.port.in.AvailabilityUseCase;
import com.urbanmove.common.messaging.EventConsumer;
import com.urbanmove.common.messaging.EventEnvelope;
import com.urbanmove.common.messaging.EventQueues;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.UUID;

/**
 * Adaptador de entrada asíncrono: traduce cada evento de dominio a la transición de estado correspondiente
 * (tabla en docs/state-machine.md). Cola durable {@code availability.events} + DLQ; idempotente por eventId.
 */
@Configuration
public class AvailabilityEventsListener {

    static final String QUEUE = "availability.events";

    private final EventConsumer consumer;
    private final AvailabilityUseCase useCase;

    public AvailabilityEventsListener(EventConsumer consumer, AvailabilityUseCase useCase) {
        this.consumer = consumer;
        this.useCase = useCase;
    }

    @Bean
    Declarables availabilityQueue() {
        return EventQueues.consumerQueue(QUEUE,
                "inventory.VehiclePurchased", "inventory.VehicleRetired",
                "reservations.VehicleReserved", "reservations.ReservationCancelled", "reservations.ReservationExpired",
                "rides.RideStarted", "rides.RideFinished",
                "telemetry.VehicleBatteryLow",
                "maintenance.VehicleWithdrawnForMaintenance", "maintenance.VehicleMaintenanceStatusChanged",
                "maintenance.VehicleReturnedToService",
                "relocation.RelocationOrderCompleted");
    }

    @RabbitListener(queues = QUEUE)
    public void onEvent(Message message) {
        consumer.handle(message, this::apply);
    }

    void apply(EventEnvelope e) {
        switch (e.eventType()) {
            case "VehiclePurchased" -> useCase.onVehiclePurchased(e.uuid("vehicleId"), e.require("vehicleType"),
                    e.require("zoneId"));
            case "VehicleReserved" -> useCase.onVehicleReserved(e.uuid("vehicleId"), e.uuid("userId"),
                    e.uuid("reservationId"));
            case "ReservationCancelled", "ReservationExpired" ->
                    useCase.onReservationReleased(e.uuid("vehicleId"), e.uuid("reservationId"));
            case "RideStarted" -> useCase.onRideStarted(e.uuid("vehicleId"), e.uuid("userId"));
            case "RideFinished" -> useCase.onRideFinished(e.uuid("vehicleId"), e.text("destinationZoneId"));
            case "VehicleBatteryLow" -> useCase.onBatteryLow(e.uuid("vehicleId"));
            case "VehicleWithdrawnForMaintenance" -> useCase.onWithdrawnForMaintenance(e.uuid("vehicleId"));
            case "VehicleMaintenanceStatusChanged" -> useCase.onMaintenanceStatusChanged(e.uuid("vehicleId"),
                    VehicleState.valueOf(e.require("state")));
            case "VehicleReturnedToService" -> useCase.onReturnedToService(e.uuid("vehicleId"), e.text("zoneId"));
            case "RelocationOrderCompleted" -> useCase.onRelocated(vehicleIds(e), e.require("targetZoneId"));
            case "VehicleRetired" -> useCase.onRetired(e.uuid("vehicleId"));
            default -> { /* evento sin efecto en la disponibilidad */ }
        }
    }

    private static List<UUID> vehicleIds(EventEnvelope e) {
        Object raw = e.payload() == null ? null : e.payload().get("vehicleIds");
        if (!(raw instanceof List<?> list)) {
            return List.of();
        }
        return list.stream().map(Object::toString).map(UUID::fromString).toList();
    }
}
