package com.urbanmove.forwarder;

import com.urbanmove.common.correlation.Correlation;
import com.urbanmove.common.messaging.EventEnvelope;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;

import java.nio.charset.StandardCharsets;

/**
 * Reenvía el cuerpo JSON del evento sin modificarlo. Si SQS falla, la excepción devuelve el mensaje a
 * RabbitMQ (reintentos configurados en application.yml) y, agotados, a la DLQ: no se pierde ningún evento.
 * Los duplicados son inofensivos: la ingesta es idempotente por eventId.
 * El correlationId del evento se pone en el MDC para seguir el mismo flujo en los logs de este servicio.
 */
@Component
public class EventForwarder {

    private static final Logger LOG = LoggerFactory.getLogger(EventForwarder.class);

    private final SqsClient sqs;
    private final String queueName;
    private final Counter forwarded;
    private volatile String queueUrl;

    public EventForwarder(SqsClient sqs, MeterRegistry registry,
                          @Value("${urbanmove.sqs.queue-name}") String queueName) {
        this.sqs = sqs;
        this.queueName = queueName;
        this.forwarded = Counter.builder("urbanmove_events_forwarded_total")
                .description("Eventos reenviados de RabbitMQ a SQS").register(registry);
    }

    @RabbitListener(queues = ForwarderConfig.QUEUE)
    public void forward(Message message) {
        String body = new String(message.getBody(), StandardCharsets.UTF_8);
        EventEnvelope event = parseOrNull(message);
        if (event != null) {
            Correlation.set(event.correlationId());
        }
        try {
            sqs.sendMessage(SendMessageRequest.builder().queueUrl(queueUrl()).messageBody(body).build());
            forwarded.increment();
            if (event != null) {
                LOG.info("Evento reenviado a SQS type={} eventId={}", event.eventType(), event.eventId());
            } else {
                LOG.warn("Mensaje sin sobre de evento válido reenviado a SQS: la ingesta decidirá si va a cuarentena");
            }
        } catch (RuntimeException e) {
            LOG.warn("Fallo reenviando a SQS: {} (se reintentará y después irá a la DLQ)", e.getMessage());
            throw e;
        } finally {
            Correlation.clear();
        }
    }

    /** El sobre solo se lee para los logs: un mensaje ilegible se reenvía igual. */
    private static EventEnvelope parseOrNull(Message message) {
        try {
            return EventEnvelope.parse(message.getBody());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private String queueUrl() {
        if (queueUrl == null) {
            queueUrl = sqs.getQueueUrl(GetQueueUrlRequest.builder().queueName(queueName).build()).queueUrl();
        }
        return queueUrl;
    }
}
