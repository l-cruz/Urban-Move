package com.urbanmove.lambda.maintenance;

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
 * Lambda: detección de necesidad de mantenimiento.
 *
 * <p>Entrada: lectura de telemetría (vehicleId, batteryLevel, usesSinceReview, hasFault).
 * Si hay batería baja, avería o demasiados usos desde la última revisión, pide al servicio de
 * maintenance que cree la orden. El servicio debe tratar (vehicleId, reason) como idempotente.
 */
public class MaintenanceDetectionHandler implements RequestHandler<Map<String, Object>, String> {

    private static final Logger LOG = Logger.getLogger(MaintenanceDetectionHandler.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();

    static final int LOW_BATTERY_THRESHOLD = 20;
    static final int MAX_USES_SINCE_REVIEW = 50;

    private static final String MAINTENANCE_URL =
            System.getenv().getOrDefault("MAINTENANCE_SERVICE_URL", "http://localhost:8089");
    private static final String INTERNAL_TOKEN = System.getenv().getOrDefault("INTERNAL_TOKEN", "");

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    @Override
    public String handleRequest(Map<String, Object> event, Context context) {
        LOG.info("MaintenanceDetection disparada: " + event);
        String vehicleId = (String) event.get("vehicleId");
        if (vehicleId == null) {
            throw new IllegalArgumentException("Falta vehicleId");
        }
        String reason = detectReason(
                number(event.get("batteryLevel"), 100),
                number(event.get("usesSinceReview"), 0),
                Boolean.TRUE.equals(event.get("hasFault")));
        if (reason == null) {
            return "NO_ACTION_REQUIRED";
        }
        createMaintenanceOrder(vehicleId, reason);
        return "MAINTENANCE_ORDER_REQUESTED vehicle=" + vehicleId + " reason=" + reason;
    }

    /** Regla de negocio pura (testeable): devuelve el motivo o null si no hace falta mantenimiento. */
    static String detectReason(int batteryLevel, int usesSinceReview, boolean hasFault) {
        if (hasFault) {
            return "FAULT_DETECTED";
        }
        if (batteryLevel < LOW_BATTERY_THRESHOLD) {
            return "LOW_BATTERY";
        }
        if (usesSinceReview >= MAX_USES_SINCE_REVIEW) {
            return "MAINTENANCE_DUE";
        }
        return null;
    }

    private static int number(Object value, int defaultValue) {
        return value instanceof Number n ? n.intValue() : defaultValue;
    }

    private void createMaintenanceOrder(String vehicleId, String reason) {
        try {
            String body = MAPPER.writeValueAsString(Map.of("vehicleId", vehicleId, "reason", reason));
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(MAINTENANCE_URL + "/internal/maintenance-orders"))
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .header("Content-Type", "application/json")
                    .header("X-Internal-Token", INTERNAL_TOKEN)
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                throw new IllegalStateException("maintenance-service respondió " + response.statusCode());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (IOException e) {
            throw new IllegalStateException("Fallo llamando a maintenance-service", e);
        }
    }
}
