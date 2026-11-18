package com.urbanmove.common.messaging;

import com.urbanmove.common.correlation.Correlation;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Publica eventos de dominio en el exchange {@code urbanmove.events} con clave {@code <source>.<eventType>}.
 * Rellena el sobre común (eventId, schemaVersion, correlationId, timestamp) para que ningún servicio lo construya a
 * mano y todos cumplan el mismo contrato.
 */
public class DomainEventPublisher {

    private static final Logger LOG = LoggerFactory.getLogger(DomainEventPublisher.class);
    static final String SCHEMA_VERSION = "1.0";

    private final RabbitTemplate rabbitTemplate;
    private final MeterRegistry metrics;
    private final String exchange;
    private final String source;

    public DomainEventPublisher(RabbitTemplate rabbitTemplate, MeterRegistry metrics, String exchange, String source) {
        this.rabbitTemplate = rabbitTemplate;
        this.metrics = metrics;
        this.exchange = exchange;
        this.source = source;
    }

    /**
     * @param fallbackCorrelationId se usa si no hay correlación en curso (p. ej. el id de la entidad cuando la
     *                              operación la dispara una Lambda o un temporizador)
     */
    public EventEnvelope publish(String eventType, Map<String, Object> payload, String fallbackCorrelationId) {
        String correlationId = Correlation.currentOr(
                fallbackCorrelationId != null ? fallbackCorrelationId : UUID.randomUUID().toString());
        EventEnvelope event = new EventEnvelope(UUID.randomUUID().toString(), eventType, SCHEMA_VERSION, source,
                correlationId, Instant.now().toString(), payload);
        rabbitTemplate.convertAndSend(exchange, source + "." + eventType, event);
        if (metrics != null) {
            metrics.counter("urbanmove_events_published_total", "type", eventType, "source", source).increment();
        }
        LOG.info("Evento publicado type={} eventId={} correlationId={}", eventType, event.eventId(), correlationId);
        return event;
    }

    public String getSource() {
        return source;
    }
}
