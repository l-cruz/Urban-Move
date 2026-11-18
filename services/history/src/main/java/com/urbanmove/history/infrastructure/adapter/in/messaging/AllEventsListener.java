package com.urbanmove.history.infrastructure.adapter.in.messaging;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.urbanmove.common.messaging.EventConsumer;
import com.urbanmove.common.messaging.EventEnvelope;
import com.urbanmove.common.messaging.EventQueues;
import com.urbanmove.history.domain.model.HistoryEntry;
import com.urbanmove.history.domain.port.in.HistoryUseCase;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;
import java.util.List;

/**
 * Suscrito a todos los eventos ({@code #}). Cola durable {@code history.events} + DLQ: si history cae, los
 * eventos se acumulan en la cola y se registran al volver (ningún otro servicio se entera de la caída).
 */
@Configuration
public class AllEventsListener {

    static final String QUEUE = "history.events";

    /** Campos del payload que identifican la entidad principal del evento, por orden de preferencia. */
    private static final List<String> REFERENCE_FIELDS =
            List.of("reservationId", "rideId", "orderId", "incidentId", "userId");

    private final EventConsumer consumer;
    private final HistoryUseCase useCase;
    private final ObjectMapper mapper;

    public AllEventsListener(EventConsumer consumer, HistoryUseCase useCase, ObjectMapper mapper) {
        this.consumer = consumer;
        this.useCase = useCase;
        this.mapper = mapper;
    }

    @Bean
    Declarables historyQueue() {
        return EventQueues.consumerQueue(QUEUE, "#");
    }

    @RabbitListener(queues = QUEUE)
    public void onEvent(Message message) {
        consumer.handle(message, event -> useCase.record(toEntry(event)));
    }

    /** Traduce el sobre del evento a una entrada indexable del historial (público para poder testearlo). */
    public HistoryEntry toEntry(EventEnvelope e) {
        String zone = e.text("zoneId") != null ? e.text("zoneId")
                : e.text("destinationZoneId") != null ? e.text("destinationZoneId") : e.text("targetZoneId");
        String reference = REFERENCE_FIELDS.stream().map(e::text).filter(v -> v != null).findFirst().orElse(null);
        return new HistoryEntry(e.eventId(), e.eventType(), e.source(), HistoryEntry.Category.of(e.eventType()),
                e.correlationId(), e.timestamp() == null ? Instant.now() : Instant.parse(e.timestamp()),
                e.text("userId"), e.text("vehicleId"), zone, reference, toJson(e));
    }

    private String toJson(EventEnvelope e) {
        try {
            return mapper.writeValueAsString(e.payload());
        } catch (JsonProcessingException ex) {
            throw new IllegalArgumentException("Payload no serializable", ex);
        }
    }
}
