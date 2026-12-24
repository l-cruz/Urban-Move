package com.urbanmove.forwarder;

import com.urbanmove.common.correlation.Correlation;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlRequest;
import software.amazon.awssdk.services.sqs.model.GetQueueUrlResponse;
import software.amazon.awssdk.services.sqs.model.SendMessageRequest;
import software.amazon.awssdk.services.sqs.model.SendMessageResponse;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EventForwarderTest {

    private final SqsClient sqs = mock(SqsClient.class);
    private final List<String> sentBodies = new ArrayList<>();
    private final List<String> correlationWhileSending = new ArrayList<>();
    private final EventForwarder forwarder = new EventForwarder(sqs, new SimpleMeterRegistry(), "cola");

    @BeforeEach
    void setUp() {
        when(sqs.getQueueUrl(any(GetQueueUrlRequest.class)))
                .thenReturn(GetQueueUrlResponse.builder().queueUrl("http://cola").build());
        when(sqs.sendMessage(any(SendMessageRequest.class))).thenAnswer(call -> {
            sentBodies.add(call.<SendMessageRequest>getArgument(0).messageBody());
            correlationWhileSending.add(Correlation.current());
            return SendMessageResponse.builder().build();
        });
    }

    private static Message message(String body) {
        return new Message(body.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void forwardsBodyUnchangedWithTheEventCorrelation() {
        String body = "{\"eventId\":\"e1\",\"eventType\":\"RideFinished\",\"correlationId\":\"demo-001\"}";
        forwarder.forward(message(body));

        assertEquals(List.of(body), sentBodies);
        assertEquals("demo-001", correlationWhileSending.get(0));
        assertNull(Correlation.current());
    }

    @Test
    void unreadableMessageIsStillForwarded() {
        forwarder.forward(message("no es json"));
        assertEquals(List.of("no es json"), sentBodies);
    }

    @Test
    void sqsFailureIsRethrownSoRabbitRetries() {
        when(sqs.sendMessage(any(SendMessageRequest.class))).thenThrow(new IllegalStateException("SQS caído"));
        assertThrows(IllegalStateException.class, () -> forwarder.forward(message("{}")));
        assertNull(Correlation.current());
    }
}
