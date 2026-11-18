package com.urbanmove.lambda.relocation;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Lambda: propuesta de órdenes de recolocación.
 *
 * <p>Regla: si una zona tiene menos de 3 recursos disponibles y más de 10 intentos de
 * reserva/viaje en la última hora, se crea una orden desde una zona con exceso hacia ella.
 * La invoca la Lambda datamart-builder tras actualizar el data mart de demanda
 * (vista dm.v_zone_status), con la zona en déficit y la zona con mayor exceso.
 */
public class RelocationProposerHandler implements RequestHandler<Map<String, Object>, String> {

    private static final Logger LOG = Logger.getLogger(RelocationProposerHandler.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();

    static final int MIN_AVAILABLE_THRESHOLD = 3;
    static final int MIN_DEMAND_ATTEMPTS = 10;

    private static final String RELOCATION_URL =
            System.getenv().getOrDefault("RELOCATION_SERVICE_URL", "http://localhost:8091");
    private static final String INTERNAL_TOKEN = System.getenv().getOrDefault("INTERNAL_TOKEN", "");

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    @Override
    public String handleRequest(Map<String, Object> event, Context context) {
        LOG.info("RelocationProposer disparada: " + event);
        String zoneId = (String) event.get("zoneId");
        String surplusZoneId = (String) event.get("surplusZoneId");
        int available = event.get("availableCount") instanceof Number n ? n.intValue() : 0;
        int demand = event.get("demandAttempts") instanceof Number n ? n.intValue() : 0;

        if (zoneId == null || surplusZoneId == null || !isDeficit(available, demand)) {
            return "NO_RELOCATION_NEEDED available=" + available + " demand=" + demand;
        }
        createRelocationOrder(zoneId, surplusZoneId, available, demand);
        return "RELOCATION_ORDER_REQUESTED from=" + surplusZoneId + " to=" + zoneId;
    }

    /** Regla de negocio pura (testeable). */
    static boolean isDeficit(int availableCount, int demandAttempts) {
        return availableCount < MIN_AVAILABLE_THRESHOLD && demandAttempts > MIN_DEMAND_ATTEMPTS;
    }

    private void createRelocationOrder(String targetZoneId, String sourceZoneId, int available, int demand) {
        try {
            String body = MAPPER.writeValueAsString(Map.of(
                    "targetZoneId", targetZoneId,
                    "sourceZoneId", sourceZoneId,
                    "reason", "DEMAND_DEFICIT available=" + available + " demand=" + demand));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(RELOCATION_URL + "/internal/relocation-orders"))
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Token", INTERNAL_TOKEN)
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                throw new IllegalStateException("relocation-service respondió " + response.statusCode());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (IOException e) {
            throw new IllegalStateException("Fallo llamando a relocation-service", e);
        }
    }
}
