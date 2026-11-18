package com.urbanmove.availability.infrastructure.config;

import com.urbanmove.availability.domain.model.VehicleState;
import com.urbanmove.availability.domain.port.out.VehicleAvailabilityRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Configuration;

/**
 * Métrica {@code urbanmove_vehicles{state=...}}: recursos por estado, leída por Prometheus en cada scrape.
 * Es la métrica técnica de "recursos disponibles" que pide el enunciado (sección 10).
 */
@Configuration
public class FleetMetrics {

    public FleetMetrics(MeterRegistry registry, VehicleAvailabilityRepository repository) {
        for (VehicleState state : VehicleState.values()) {
            Gauge.builder("urbanmove_vehicles", repository, r -> r.countByState(state))
                    .description("Recursos de la flota por estado operativo")
                    .tag("state", state.name())
                    .register(registry);
        }
    }
}
