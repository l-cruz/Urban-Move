package com.urbanmove.lambda.ingestion;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AnalyticIngestionHandlerTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void rawKeyIsPartitionedByDateAndSource() {
        Instant ts = Instant.parse("2026-09-10T14:35:00Z");
        assertEquals("raw/year=2026/month=09/day=10/source=rides/abc.json",
                AnalyticIngestionHandler.rawKey(ts, "rides", "abc"));
    }

    @Test
    void trustedKeyIsPartitionedByTypeAndHour() {
        Instant ts = Instant.parse("2026-09-10T14:35:00Z");
        assertEquals("trusted/event_type=RideFinished/year=2026/month=09/day=10/hour=14/abc.json",
                AnalyticIngestionHandler.trustedKey(ts, "RideFinished", "abc"));
    }

    @Test
    void validEventHasNoMissingField() throws Exception {
        var event = MAPPER.readTree("""
                {"eventId":"1","eventType":"RideStarted","timestamp":"2026-09-10T14:35:00Z",
                 "source":"rides","schemaVersion":"1.0","correlationId":"c1","payload":{}}""");
        assertNull(AnalyticIngestionHandler.firstMissingField(event));
    }

    @Test
    void missingCorrelationIdIsDetected() throws Exception {
        var event = MAPPER.readTree("""
                {"eventId":"1","eventType":"RideStarted","timestamp":"2026-09-10T14:35:00Z",
                 "source":"rides","schemaVersion":"1.0"}""");
        assertEquals("correlationId", AnalyticIngestionHandler.firstMissingField(event));
    }

    @Test
    void badTimestampIsDetected() throws Exception {
        var event = MAPPER.readTree("""
                {"eventId":"1","eventType":"X","timestamp":"ayer","source":"s",
                 "schemaVersion":"1.0","correlationId":"c"}""");
        assertEquals("timestamp(ISO-8601)", AnalyticIngestionHandler.firstMissingField(event));
    }
}
