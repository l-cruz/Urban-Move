package com.urbanmove.common.messaging;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EventEnvelopeTest {

    private static byte[] json(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void parsesEnvelopeAndPayloadFields() {
        EventEnvelope e = EventEnvelope.parse(json("""
                {"eventId":"e1","eventType":"RideFinished","schemaVersion":"1.0","source":"rides",
                 "correlationId":"c1","timestamp":"2026-09-10T14:35:00Z","extra":"ignored",
                 "payload":{"vehicleId":"v1","durationSeconds":120}}"""));

        assertEquals("RideFinished", e.eventType());
        assertEquals("v1", e.require("vehicleId"));
        assertEquals(120, e.integer("durationSeconds"));
        assertNull(e.text("missing"));
    }

    @Test
    void rejectsMessagesThatAreNotEvents() {
        assertThrows(IllegalArgumentException.class, () -> EventEnvelope.parse(json("no es json")));
        assertThrows(IllegalArgumentException.class, () -> EventEnvelope.parse(json("{\"payload\":{}}")));
    }

    @Test
    void missingRequiredFieldIsAnError() {
        EventEnvelope e = EventEnvelope.parse(json("{\"eventId\":\"e1\",\"eventType\":\"X\",\"payload\":{}}"));
        assertThrows(IllegalArgumentException.class, () -> e.require("vehicleId"));
    }
}
