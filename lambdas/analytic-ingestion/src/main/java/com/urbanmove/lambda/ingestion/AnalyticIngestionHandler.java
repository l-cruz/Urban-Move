package com.urbanmove.lambda.ingestion;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.SQSBatchResponse;
import com.amazonaws.services.lambda.runtime.events.SQSEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3ClientBuilder;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

import java.net.URI;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

/**
 * Lambda: ingesta analítica al Data Lake.
 *
 * <p>Disparada por la cola SQS {@code urbanmove-ingest} (alimentada por el event-forwarder desde
 * RabbitMQ). Por cada evento de dominio:
 * <ol>
 *   <li>Guarda el mensaje tal cual en <b>raw</b>: {@code raw/year=/month=/day=/source=/{eventId}.json}</li>
 *   <li>Si cumple el contrato del sobre de eventos, lo copia a <b>trusted</b>:
 *       {@code trusted/event_type=/year=/month=/day=/hour=/{eventId}.json}</li>
 *   <li>Si no lo cumple, lo deja en {@code quarantine/} para revisión (no se reintenta eternamente).</li>
 * </ol>
 *
 * <p>Idempotencia: la clave del objeto contiene el eventId, así que reprocesar un mensaje duplicado
 * sobrescribe el mismo objeto. Errores transitorios (S3 caído) se devuelven como fallos parciales del
 * batch para que SQS reintente y, tras agotar reintentos, lo mande a la DLQ.
 */
public class AnalyticIngestionHandler implements RequestHandler<SQSEvent, SQSBatchResponse> {

    private static final Logger LOG = Logger.getLogger(AnalyticIngestionHandler.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();

    static final List<String> REQUIRED_FIELDS =
            List.of("eventId", "eventType", "timestamp", "source", "schemaVersion", "correlationId");

    private static final String BUCKET = System.getenv().getOrDefault("DATALAKE_BUCKET", "urbanmove-datalake");

    private final S3Client s3 = buildClient();

    @Override
    public SQSBatchResponse handleRequest(SQSEvent sqsEvent, Context context) {
        List<SQSBatchResponse.BatchItemFailure> failures = new ArrayList<>();
        for (SQSEvent.SQSMessage message : sqsEvent.getRecords()) {
            try {
                ingest(message.getBody());
            } catch (Exception e) {
                LOG.severe("Fallo ingiriendo messageId=" + message.getMessageId() + ": " + e.getMessage());
                failures.add(new SQSBatchResponse.BatchItemFailure(message.getMessageId()));
            }
        }
        return new SQSBatchResponse(failures);
    }

    void ingest(String body) throws Exception {
        JsonNode event;
        try {
            event = MAPPER.readTree(body);
        } catch (Exception parseError) {
            put(quarantineKey(java.util.UUID.randomUUID().toString()), body);
            return;
        }
        String missing = firstMissingField(event);
        if (missing != null) {
            LOG.warning("Evento inválido (falta " + missing + "), a cuarentena");
            put(quarantineKey(event.path("eventId").asText(java.util.UUID.randomUUID().toString())), body);
            return;
        }
        Instant ts = Instant.parse(event.get("timestamp").asText());
        String eventId = event.get("eventId").asText();
        put(rawKey(ts, event.get("source").asText(), eventId), body);
        put(trustedKey(ts, event.get("eventType").asText(), eventId), body);
        LOG.info("Evento " + eventId + " (" + event.get("eventType").asText() + ") ingerido");
    }

    // ── Funciones puras (testeadas en AnalyticIngestionHandlerTest) ──────────────────────────

    static String firstMissingField(JsonNode event) {
        for (String field : REQUIRED_FIELDS) {
            if (!event.hasNonNull(field) || event.get(field).asText().isBlank()) {
                return field;
            }
        }
        try {
            Instant.parse(event.get("timestamp").asText());
        } catch (Exception e) {
            return "timestamp(ISO-8601)";
        }
        return null;
    }

    static String rawKey(Instant ts, String source, String eventId) {
        ZonedDateTime t = ts.atZone(ZoneOffset.UTC);
        return String.format("raw/year=%04d/month=%02d/day=%02d/source=%s/%s.json",
                t.getYear(), t.getMonthValue(), t.getDayOfMonth(), source, eventId);
    }

    static String trustedKey(Instant ts, String eventType, String eventId) {
        ZonedDateTime t = ts.atZone(ZoneOffset.UTC);
        return String.format("trusted/event_type=%s/year=%04d/month=%02d/day=%02d/hour=%02d/%s.json",
                eventType, t.getYear(), t.getMonthValue(), t.getDayOfMonth(), t.getHour(), eventId);
    }

    static String quarantineKey(String id) {
        return "quarantine/" + id + ".json";
    }

    // ── Infraestructura ──────────────────────────────────────────────────────────────────────

    private void put(String key, String json) {
        s3.putObject(PutObjectRequest.builder().bucket(BUCKET).key(key).contentType("application/json").build(),
                RequestBody.fromString(json));
    }

    private static S3Client buildClient() {
        S3ClientBuilder builder = S3Client.builder()
                .region(Region.of(System.getenv().getOrDefault("AWS_REGION", "us-east-1")))
                .credentialsProvider(DefaultCredentialsProvider.create());
        String endpoint = System.getenv("AWS_ENDPOINT_URL");
        if (endpoint != null && !endpoint.isBlank()) {
            builder.endpointOverride(URI.create(endpoint)).forcePathStyle(true);
        }
        return builder.build();
    }
}
