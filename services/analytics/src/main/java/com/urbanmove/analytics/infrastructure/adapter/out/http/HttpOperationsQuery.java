package com.urbanmove.analytics.infrastructure.adapter.out.http;

import com.urbanmove.analytics.domain.model.AnalyticsModels.OrderStats;
import com.urbanmove.analytics.domain.model.AnalyticsModels.QueueDepth;
import com.urbanmove.analytics.domain.model.AnalyticsModels.ServiceHealth;
import com.urbanmove.analytics.domain.port.out.OperationsQuery;
import com.urbanmove.analytics.infrastructure.config.AnalyticsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Consultas en tiempo real a otros servicios. Los timeouts cortos (application.yml) evitan que un servicio caído
 * deje colgado el dashboard; las comprobaciones de salud se hacen en paralelo con hilos virtuales.
 */
@Component
public class HttpOperationsQuery implements OperationsQuery {

    private static final Logger LOG = LoggerFactory.getLogger(HttpOperationsQuery.class);
    private static final ParameterizedTypeReference<Map<String, Long>> STATS = new ParameterizedTypeReference<>() { };
    private static final ParameterizedTypeReference<List<Map<String, Object>>> QUEUES =
            new ParameterizedTypeReference<>() { };

    private final RestClient.Builder builder;
    private final AnalyticsProperties properties;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public HttpOperationsQuery(RestClient.Builder builder, AnalyticsProperties properties) {
        this.builder = builder;
        this.properties = properties;
    }

    @Override
    public OrderStats maintenanceOrders() {
        return stats("maintenance", "/api/v1/maintenance/orders/stats");
    }

    @Override
    public OrderStats relocationOrders() {
        return stats("relocation", "/api/v1/relocation/orders/stats");
    }

    private OrderStats stats(String service, String path) {
        try {
            Map<String, Long> byStatus = builder.build().get().uri(url(service) + path).retrieve().body(STATS);
            return new OrderStats(true, byStatus == null ? Map.of() : byStatus);
        } catch (RestClientException e) {
            LOG.warn("{} no responde ({}): sus órdenes no aparecerán en el dashboard", service, e.getMessage());
            return OrderStats.unavailable();
        }
    }

    @Override
    public List<ServiceHealth> servicesHealth() {
        List<CompletableFuture<ServiceHealth>> checks = properties.services().keySet().stream()
                .map(key -> CompletableFuture.supplyAsync(() -> probe(key.replace("-url", "")), executor))
                .toList();
        return checks.stream().map(CompletableFuture::join)
                .sorted(Comparator.comparing(ServiceHealth::name))
                .toList();
    }

    private ServiceHealth probe(String service) {
        long start = System.nanoTime();
        try {
            Map<String, Object> body = builder.build().get().uri(url(service) + "/actuator/health").retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() { });
            String status = body == null ? "UNKNOWN" : String.valueOf(body.get("status"));
            return new ServiceHealth(service, status, elapsedMs(start));
        } catch (HttpStatusCodeException e) {
            // Actuator responde 503 cuando el servicio está arrancado pero alguna dependencia suya falla.
            return new ServiceHealth(service, "DOWN", elapsedMs(start));
        } catch (RestClientException e) {
            return new ServiceHealth(service, "UNREACHABLE", null);
        }
    }

    @Override
    public Optional<List<QueueDepth>> deadLetterQueues() {
        AnalyticsProperties.RabbitManagement mgmt = properties.rabbitmqManagement();
        if (mgmt == null || mgmt.url() == null) {
            return Optional.empty();
        }
        try {
            List<Map<String, Object>> queues = builder.build().get().uri(mgmt.url() + "/api/queues")
                    .headers(h -> h.setBasicAuth(mgmt.username(), mgmt.password()))
                    .retrieve().body(QUEUES);
            if (queues == null) {
                return Optional.of(List.of());
            }
            return Optional.of(queues.stream()
                    .filter(q -> String.valueOf(q.get("name")).endsWith(".dlq"))
                    .map(q -> new QueueDepth(String.valueOf(q.get("name")),
                            q.get("messages") instanceof Number n ? n.longValue() : 0L))
                    .sorted(Comparator.comparing(QueueDepth::queue))
                    .toList());
        } catch (RestClientException e) {
            LOG.warn("API de gestión de RabbitMQ no disponible: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private String url(String service) {
        String url = properties.services().get(service + "-url");
        if (url == null) {
            throw new IllegalStateException("Falta urbanmove.services." + service + "-url");
        }
        return url;
    }

    private static Long elapsedMs(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000;
    }
}
