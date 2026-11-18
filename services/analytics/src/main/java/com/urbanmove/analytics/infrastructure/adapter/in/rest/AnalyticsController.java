package com.urbanmove.analytics.infrastructure.adapter.in.rest;

import com.urbanmove.analytics.domain.model.AnalyticsModels.DemandRow;
import com.urbanmove.analytics.domain.model.AnalyticsModels.FleetStatus;
import com.urbanmove.analytics.domain.model.AnalyticsModels.HourlyDemand;
import com.urbanmove.analytics.domain.model.AnalyticsModels.MaintenanceDowntime;
import com.urbanmove.analytics.domain.model.AnalyticsModels.OrdersSummary;
import com.urbanmove.analytics.domain.model.AnalyticsModels.OriginDestination;
import com.urbanmove.analytics.domain.model.AnalyticsModels.Overview;
import com.urbanmove.analytics.domain.model.AnalyticsModels.SystemHealth;
import com.urbanmove.analytics.domain.model.AnalyticsModels.ZoneStatus;
import com.urbanmove.analytics.domain.port.in.AnalyticsUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** API de analítica operacional: la consume el dashboard (enunciado 3.3). */
@RestController
@RequestMapping("/api/v1/analytics")
@Tag(name = "Analytics", description = "Indicadores agregados para el dashboard operativo")
public class AnalyticsController {

    private final AnalyticsUseCase useCase;

    public AnalyticsController(AnalyticsUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping("/overview")
    @Operation(summary = "Resumen para la portada del dashboard (flota, zonas, órdenes y salud)")
    public Overview overview() {
        return useCase.overview();
    }

    @GetMapping("/fleet")
    @Operation(summary = "Recursos disponibles, reservados, en uso, en carga, en reparación y retirados (por zona)")
    public FleetStatus fleet() {
        return useCase.fleet();
    }

    @GetMapping("/demand")
    @Operation(summary = "Reservas y viajes iniciados por franja horaria, zona y tipo de recurso")
    public List<DemandRow> demand(@RequestParam(defaultValue = "24") int hours,
                                  @RequestParam(required = false) String zoneId,
                                  @RequestParam(required = false) String vehicleType) {
        return useCase.demand(hours, zoneId, vehicleType);
    }

    @GetMapping("/demand/by-hour")
    @Operation(summary = "Demanda agregada por franja horaria y tipo de recurso")
    public List<HourlyDemand> demandByHour(@RequestParam(defaultValue = "24") int hours) {
        return useCase.demandByHour(hours);
    }

    @GetMapping("/zones")
    @Operation(summary = "Zonas con déficit o exceso (misma regla que dispara la recolocación)")
    public List<ZoneStatus> zones() {
        return useCase.zones();
    }

    @GetMapping("/rides/top-routes")
    @Operation(summary = "Orígenes y destinos más frecuentes y duración media")
    public List<OriginDestination> topRoutes(@RequestParam(defaultValue = "10") int limit) {
        return useCase.topOriginDestinations(limit);
    }

    @GetMapping("/maintenance/downtime")
    @Operation(summary = "Tiempo fuera de servicio por motivo y recursos que siguen retirados")
    public MaintenanceDowntime downtime() {
        return useCase.maintenanceDowntime();
    }

    @GetMapping("/orders")
    @Operation(summary = "Órdenes de mantenimiento y recolocación por estado (abiertas, en curso, completadas)")
    public OrdersSummary orders() {
        return useCase.orders();
    }

    @GetMapping("/health")
    @Operation(summary = "Servicios activos y eventos fallidos (mensajes en las colas DLQ)")
    public SystemHealth health() {
        return useCase.health();
    }
}
