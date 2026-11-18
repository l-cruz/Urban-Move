package com.urbanmove.identity.infrastructure.adapter.out.messaging;

import com.urbanmove.common.messaging.DomainEventPublisher;
import com.urbanmove.identity.domain.model.Credential;
import com.urbanmove.identity.domain.port.out.IdentityEventPublisher;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** Publica UserRegistered. Nunca incluye la contraseña ni su hash. */
@Component
public class RabbitIdentityEventPublisher implements IdentityEventPublisher {

    private final DomainEventPublisher publisher;

    public RabbitIdentityEventPublisher(DomainEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void userRegistered(Credential c, String fullName, String phone) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("userId", c.getId().toString());
        payload.put("email", c.getEmail());
        payload.put("role", c.getRole().name());
        payload.put("fullName", fullName);
        payload.put("phone", phone);
        publisher.publish("UserRegistered", payload, c.getId().toString());
    }
}
