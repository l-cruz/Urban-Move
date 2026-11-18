package com.urbanmove.common.messaging;

import com.urbanmove.common.correlation.Correlation;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.function.Consumer;

/**
 * Plantilla de consumo de eventos usada por todos los listeners:
 * <ol>
 *   <li>Lee el sobre; si el mensaje es ilegible va directo a la DLQ (reintentarlo no lo arregla).</li>
 *   <li>Pone el correlationId del evento en el MDC: los logs y los eventos que se publiquen después continúan
 *       el mismo flujo.</li>
 *   <li>En una única transacción registra el eventId en {@code processed_events} y aplica el cambio: si el evento
 *       ya se procesó se ignora (idempotencia); si el cambio falla se deshace todo y el broker reintenta
 *       (application.yml: 4 intentos con espera creciente) y después lo manda a la DLQ.</li>
 * </ol>
 */
public class EventConsumer {

    private static final Logger LOG = LoggerFactory.getLogger(EventConsumer.class);

    private final ProcessedEvents processedEvents;
    private final TransactionTemplate transactionTemplate;
    private final MeterRegistry metrics;

    public EventConsumer(ProcessedEvents processedEvents, TransactionTemplate transactionTemplate,
                         MeterRegistry metrics) {
        this.processedEvents = processedEvents;
        this.transactionTemplate = transactionTemplate;
        this.metrics = metrics;
    }

    public void handle(Message message, Consumer<EventEnvelope> handler) {
        EventEnvelope event;
        try {
            event = EventEnvelope.parse(message.getBody());
        } catch (IllegalArgumentException e) {
            count("unknown", "invalid");
            LOG.error("Mensaje descartado a la DLQ: {}", e.getMessage());
            throw new AmqpRejectAndDontRequeueException("Evento ilegible", e);
        }

        Correlation.set(event.correlationId());
        try {
            Boolean firstTime = transactionTemplate.execute(status -> {
                if (!processedEvents.markIfFirst(event.eventId(), event.eventType())) {
                    return false;
                }
                handler.accept(event);
                return true;
            });
            if (Boolean.TRUE.equals(firstTime)) {
                count(event.eventType(), "processed");
                LOG.info("Evento consumido type={} eventId={}", event.eventType(), event.eventId());
            } else {
                count(event.eventType(), "duplicate");
                LOG.info("Evento duplicado ignorado type={} eventId={}", event.eventType(), event.eventId());
            }
        } catch (RuntimeException e) {
            count(event.eventType(), "failed");
            LOG.warn("Fallo procesando type={} eventId={}: {} (se reintentará y después irá a la DLQ)",
                    event.eventType(), event.eventId(), e.getMessage());
            throw e;
        } finally {
            Correlation.clear();
        }
    }

    private void count(String type, String result) {
        if (metrics != null) {
            metrics.counter("urbanmove_events_consumed_total", "type", type, "result", result).increment();
        }
    }
}
