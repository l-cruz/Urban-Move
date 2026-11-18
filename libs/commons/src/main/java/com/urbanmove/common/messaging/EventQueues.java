package com.urbanmove.common.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;

import java.util.ArrayList;
import java.util.List;

/**
 * Declara la cola de un consumidor según ADR-002: cola durable propia + DLQ ({@code <cola>.dlq}) a través del
 * dead-letter exchange. Si el consumidor está caído los mensajes se acumulan; si falla tras los reintentos, el
 * mensaje va a la DLQ para revisarlo y reprocesarlo (no se pierde).
 */
public final class EventQueues {

    public static final String EVENTS_EXCHANGE = "urbanmove.events";
    public static final String DEAD_LETTER_EXCHANGE = "urbanmove.events.dlx";

    private EventQueues() { }

    /**
     * @param queueName   nombre de la cola, p. ej. {@code availability.events}
     * @param routingKeys claves {@code <productor>.<EventType>} a las que se suscribe ({@code #} = todas)
     */
    public static Declarables consumerQueue(String queueName, String... routingKeys) {
        TopicExchange events = new TopicExchange(EVENTS_EXCHANGE, true, false);
        TopicExchange deadLetters = new TopicExchange(DEAD_LETTER_EXCHANGE, true, false);
        String dlqName = queueName + ".dlq";

        Queue queue = QueueBuilder.durable(queueName)
                .withArgument("x-dead-letter-exchange", DEAD_LETTER_EXCHANGE)
                .withArgument("x-dead-letter-routing-key", dlqName)
                .build();
        Queue dlq = QueueBuilder.durable(dlqName).build();

        List<Declarable> declarables = new ArrayList<>(List.of(events, deadLetters, queue, dlq,
                BindingBuilder.bind(dlq).to(deadLetters).with(dlqName)));
        for (String key : routingKeys) {
            Binding binding = BindingBuilder.bind(queue).to(events).with(key);
            declarables.add(binding);
        }
        return new Declarables(declarables);
    }
}
