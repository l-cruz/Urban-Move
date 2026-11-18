package com.urbanmove.maintenance.infrastructure.config;

import com.urbanmove.maintenance.domain.model.OrderStatus;
import com.urbanmove.maintenance.domain.port.out.MaintenanceOrderRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Configuration;

/** Métrica {@code urbanmove_maintenance_orders{status=...}} para Prometheus/Grafana (enunciado, sección 10). */
@Configuration
public class MaintenanceMetrics {

    public MaintenanceMetrics(MeterRegistry registry, MaintenanceOrderRepository orders) {
        for (OrderStatus status : OrderStatus.values()) {
            Gauge.builder("urbanmove_maintenance_orders", orders, o -> o.countByStatus(status))
                    .description("Órdenes de mantenimiento por estado")
                    .tag("status", status.name())
                    .register(registry);
        }
    }
}
