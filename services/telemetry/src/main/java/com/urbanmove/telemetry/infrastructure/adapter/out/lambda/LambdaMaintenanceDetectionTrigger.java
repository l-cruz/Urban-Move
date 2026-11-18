package com.urbanmove.telemetry.infrastructure.adapter.out.lambda;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.urbanmove.common.correlation.Correlation;
import com.urbanmove.telemetry.domain.model.VehicleTelemetry;
import com.urbanmove.telemetry.domain.port.out.MaintenanceDetectionTrigger;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.lambda.LambdaClient;
import software.amazon.awssdk.services.lambda.model.InvocationType;
import software.amazon.awssdk.services.lambda.model.InvokeRequest;

import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Invoca de forma asíncrona (InvocationType.EVENT) la Lambda maintenance-detection con la lectura del recurso.
 * La Lambda aplica la regla y llama a POST /internal/maintenance-orders.
 *
 * <p>Tolerancia a fallos: si LocalStack/AWS o la función no están disponibles se registra un aviso y la métrica
 * {@code urbanmove_lambda_invocations_total{result="failed"}}, pero la lectura se guarda igual. La orden de
 * mantenimiento se crea de todos modos porque maintenance también consume VehicleBatteryLow/VehicleFaultDetected
 * (y crear la orden es idempotente por recurso).
 */
@Component
public class LambdaMaintenanceDetectionTrigger implements MaintenanceDetectionTrigger {

    private static final Logger LOG = LoggerFactory.getLogger(LambdaMaintenanceDetectionTrigger.class);

    private final boolean enabled;
    private final String functionName;
    private final String endpoint;
    private final String region;
    private final ObjectMapper mapper;
    private final MeterRegistry metrics;
    private volatile LambdaClient client;

    public LambdaMaintenanceDetectionTrigger(
            @Value("${urbanmove.lambda.maintenance-detection.enabled:true}") boolean enabled,
            @Value("${urbanmove.lambda.maintenance-detection.function-name:maintenance-detection}") String functionName,
            @Value("${urbanmove.lambda.maintenance-detection.endpoint:}") String endpoint,
            @Value("${urbanmove.lambda.maintenance-detection.region:us-east-1}") String region,
            ObjectMapper mapper, MeterRegistry metrics) {
        this.enabled = enabled;
        this.functionName = functionName;
        this.endpoint = endpoint;
        this.region = region;
        this.mapper = mapper;
        this.metrics = metrics;
    }

    @Override
    public void requestCheck(VehicleTelemetry t) {
        if (!enabled) {
            return;
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("vehicleId", t.getVehicleId().toString());
            payload.put("batteryLevel", t.getBatteryLevel());
            payload.put("usesSinceReview", t.getUsesSinceReview());
            payload.put("hasFault", t.isHasFault());
            payload.put("correlationId", Correlation.current());
            client().invoke(InvokeRequest.builder()
                    .functionName(functionName)
                    .invocationType(InvocationType.EVENT)
                    .payload(SdkBytes.fromUtf8String(mapper.writeValueAsString(payload)))
                    .build());
            count("ok");
            LOG.info("Lambda {} invocada para el recurso {}", functionName, t.getVehicleId());
        } catch (JsonProcessingException | RuntimeException e) {
            count("failed");
            LOG.warn("No se pudo invocar la Lambda {} ({}). La orden se creará por el evento de telemetría.",
                    functionName, e.getMessage());
        }
    }

    private LambdaClient client() {
        if (client == null) {
            synchronized (this) {
                if (client == null) {
                    var builder = LambdaClient.builder()
                            .region(Region.of(region))
                            .credentialsProvider(DefaultCredentialsProvider.create())
                            .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(3)));
                    if (endpoint != null && !endpoint.isBlank()) {
                        builder.endpointOverride(URI.create(endpoint));
                    }
                    client = builder.build();
                }
            }
        }
        return client;
    }

    private void count(String result) {
        metrics.counter("urbanmove_lambda_invocations_total", "function", functionName, "result", result)
                .increment();
    }
}
