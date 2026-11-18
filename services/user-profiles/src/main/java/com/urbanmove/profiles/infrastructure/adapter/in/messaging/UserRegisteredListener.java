package com.urbanmove.profiles.infrastructure.adapter.in.messaging;

import com.urbanmove.common.messaging.EventConsumer;
import com.urbanmove.common.messaging.EventQueues;
import com.urbanmove.profiles.domain.port.in.ProfileUseCase;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Crea el perfil cuando identity registra un usuario. Si user-profiles está caído, el registro funciona igual
 * (identity no depende de este servicio) y el perfil se crea al volver, desde la cola durable.
 */
@Configuration
public class UserRegisteredListener {

    static final String QUEUE = "profiles.events";

    private final EventConsumer consumer;
    private final ProfileUseCase useCase;

    public UserRegisteredListener(EventConsumer consumer, ProfileUseCase useCase) {
        this.consumer = consumer;
        this.useCase = useCase;
    }

    @Bean
    Declarables profilesQueue() {
        return EventQueues.consumerQueue(QUEUE, "identity.UserRegistered");
    }

    @RabbitListener(queues = QUEUE)
    public void onEvent(Message message) {
        consumer.handle(message, e -> useCase.createFromRegistration(e.uuid("userId"), e.require("email"),
                e.text("role"), e.text("fullName"), e.text("phone")));
    }
}
