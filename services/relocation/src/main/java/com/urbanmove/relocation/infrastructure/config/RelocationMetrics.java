package com.urbanmove.relocation.infrastructure.config;

import com.urbanmove.relocation.domain.model.RelocationStatus;
import com.urbanmove.relocation.domain.port.out.RelocationOrderRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Configuration;

/** Métrica {@code urbanmove_relocation_orders{status=...}} para Prometheus/Grafana. */
@Configuration
public class RelocationMetrics {

    public RelocationMetrics(MeterRegistry registry, RelocationOrderRepository orders) {
        for (RelocationStatus status : RelocationStatus.values()) {
            Gauge.builder("urbanmove_relocation_orders", orders, o -> o.countByStatus(status))
                    .description("Órdenes de recolocación por estado")
                    .tag("status", status.name())
                    .register(registry);
        }
    }
}
