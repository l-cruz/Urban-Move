package com.urbanmove.forwarder;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.SqsClientBuilder;

import java.net.URI;

@Configuration
public class ForwarderConfig {

    public static final String QUEUE = "urbanmove.datalake.ingest";
    public static final String DLQ = "urbanmove.datalake.ingest.dlq";

    @Bean
    TopicExchange eventsExchange(@Value("${urbanmove.messaging.exchange}") String name) {
        return new TopicExchange(name, true, false);
    }

    @Bean
    TopicExchange deadLetterExchange() {
        return new TopicExchange("urbanmove.events.dlx", true, false);
    }

    /** Cola durable; los mensajes rechazados tras los reintentos van a la DLQ (no se pierden). */
    @Bean
    Queue ingestQueue() {
        return QueueBuilder.durable(QUEUE)
                .withArgument("x-dead-letter-exchange", "urbanmove.events.dlx")
                .withArgument("x-dead-letter-routing-key", DLQ)
                .build();
    }

    @Bean
    Queue ingestDlq() {
        return QueueBuilder.durable(DLQ).build();
    }

    @Bean
    Binding ingestBinding(Queue ingestQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(ingestQueue).to(eventsExchange).with("#");
    }

    @Bean
    Binding dlqBinding(Queue ingestDlq, TopicExchange deadLetterExchange) {
        return BindingBuilder.bind(ingestDlq).to(deadLetterExchange).with(DLQ);
    }

    @Bean
    SqsClient sqsClient(@Value("${urbanmove.sqs.endpoint:}") String endpoint,
                        @Value("${urbanmove.sqs.region:us-east-1}") String region) {
        SqsClientBuilder builder = SqsClient.builder().region(Region.of(region))
                .credentialsProvider(DefaultCredentialsProvider.create());
        if (!endpoint.isBlank()) {
            builder.endpointOverride(URI.create(endpoint));
        }
        return builder.build();
    }
}
