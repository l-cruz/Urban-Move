package com.urbanmove.lambda.expiry;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.ScheduledEvent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.logging.Logger;

/**
 * Lambda: expiración de reservas.
 *
 * <p>Se ejecuta cada 5 minutos (regla de EventBridge). Llama al endpoint interno del
 * microservicio de reservas, que expira las reservas PENDING que superan el TTL y publica
 * un evento ReservationExpired por cada una. Si el servicio responde con error, la Lambda
 * falla y EventBridge/Lambda reintentan; la operación es idempotente (solo toca PENDING).
 */
public class ReservationExpiryHandler implements RequestHandler<ScheduledEvent, String> {

    private static final Logger LOG = Logger.getLogger(ReservationExpiryHandler.class.getName());

    private static final String RESERVATIONS_URL =
            System.getenv().getOrDefault("RESERVATIONS_SERVICE_URL", "http://localhost:8087");
    private static final String INTERNAL_TOKEN = System.getenv().getOrDefault("INTERNAL_TOKEN", "");

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    @Override
    public String handleRequest(ScheduledEvent event, Context context) {
        LOG.info("ReservationExpiry disparada");
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(RESERVATIONS_URL + "/internal/reservations/expire"))
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .header("X-Internal-Token", INTERNAL_TOKEN)
                    .build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 300) {
                throw new IllegalStateException("reservations-service respondió " + response.statusCode());
            }
            LOG.info("Expiración OK: " + response.body());
            return "OK: " + response.body();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Fallo llamando a reservations-service", e);
        }
    }
}
