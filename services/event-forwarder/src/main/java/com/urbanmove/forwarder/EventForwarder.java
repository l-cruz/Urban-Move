package com.urbanmove.forwarder;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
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
 */
@Component
public class EventForwarder {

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
        sqs.sendMessage(SendMessageRequest.builder().queueUrl(queueUrl()).messageBody(body).build());
        forwarded.increment();
    }

    private String queueUrl() {
        if (queueUrl == null) {
            queueUrl = sqs.getQueueUrl(GetQueueUrlRequest.builder().queueName(queueName).build()).queueUrl();
        }
        return queueUrl;
    }
}
