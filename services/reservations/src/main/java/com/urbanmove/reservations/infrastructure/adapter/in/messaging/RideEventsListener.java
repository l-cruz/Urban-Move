package com.urbanmove.reservations.infrastructure.adapter.in.messaging;

import com.urbanmove.common.messaging.EventConsumer;
import com.urbanmove.common.messaging.EventQueues;
import com.urbanmove.reservations.domain.port.in.ReservationUseCase;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.UUID;

/**
 * Adaptador de entrada asíncrono: cuando empieza un viaje sobre un recurso reservado, la reserva pasa a FULFILLED.
 * Cola durable propia {@code reservations.events} con DLQ; el procesamiento es idempotente por eventId.
 */
@Configuration
public class RideEventsListener {

    static final String QUEUE = "reservations.events";

    private final EventConsumer consumer;
    private final ReservationUseCase useCase;

    public RideEventsListener(EventConsumer consumer, ReservationUseCase useCase) {
        this.consumer = consumer;
        this.useCase = useCase;
    }

    @Bean
    Declarables reservationsQueue() {
        return EventQueues.consumerQueue(QUEUE, "rides.RideStarted");
    }

    @RabbitListener(queues = QUEUE)
    public void onEvent(Message message) {
        consumer.handle(message, event -> {
            UUID reservationId = event.uuid("reservationId");
            if (reservationId != null) {
                useCase.fulfillReservation(reservationId);
            }
        });
    }
}
