package com.urbanmove.analytics.application.usecase;

import com.urbanmove.analytics.domain.model.AnalyticsModels.DemandRow;
import com.urbanmove.analytics.domain.model.AnalyticsModels.FleetStatus;
import com.urbanmove.analytics.domain.model.AnalyticsModels.HourlyDemand;
import com.urbanmove.analytics.domain.model.AnalyticsModels.MaintenanceDowntime;
import com.urbanmove.analytics.domain.model.AnalyticsModels.OrdersSummary;
import com.urbanmove.analytics.domain.model.AnalyticsModels.OriginDestination;
import com.urbanmove.analytics.domain.model.AnalyticsModels.Overview;
import com.urbanmove.analytics.domain.model.AnalyticsModels.QueueDepth;
import com.urbanmove.analytics.domain.model.AnalyticsModels.ServiceHealth;
import com.urbanmove.analytics.domain.model.AnalyticsModels.SystemHealth;
import com.urbanmove.analytics.domain.model.AnalyticsModels.ZoneStatus;
import com.urbanmove.analytics.domain.port.in.AnalyticsUseCase;
import com.urbanmove.analytics.domain.port.out.DatamartQuery;
import com.urbanmove.analytics.domain.port.out.OperationsQuery;
import com.urbanmove.common.error.DependencyUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Analítica operacional. Los indicadores de negocio salen de los data marts (no consulta las bases de datos de
 * los otros servicios); los de operación en tiempo real (órdenes abiertas, salud, DLQ) salen de las APIs de sus
 * servicios dueños. Así la analítica nunca bloquea reservas ni viajes (enunciado 7.2).
 */
@Service
public class AnalyticsService implements AnalyticsUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(AnalyticsService.class);
    static final int MAX_HOURS = 24 * 7;

    private final DatamartQuery datamarts;
    private final OperationsQuery operations;

    public AnalyticsService(DatamartQuery datamarts, OperationsQuery operations) {
        this.datamarts = datamarts;
        this.operations = operations;
    }

    @Override
    public FleetStatus fleet() {
        return datamarts.fleet();
    }

    @Override
    public List<DemandRow> demand(int hours, String zoneId, String vehicleType) {
        return datamarts.demand(clampHours(hours), zoneId, vehicleType);
    }

    @Override
    public List<HourlyDemand> demandByHour(int hours) {
        return datamarts.demandByHour(clampHours(hours));
    }

    @Override
    public List<ZoneStatus> zones() {
        return datamarts.zones();
    }

    @Override
    public List<OriginDestination> topOriginDestinations(int limit) {
        return datamarts.topOriginDestinations(Math.max(1, Math.min(limit, 100)));
    }

    @Override
    public MaintenanceDowntime maintenanceDowntime() {
        return datamarts.maintenanceDowntime();
    }

    @Override
    public OrdersSummary orders() {
        return new OrdersSummary(operations.maintenanceOrders(), operations.relocationOrders());
    }

    @Override
    public SystemHealth health() {
        List<ServiceHealth> services = operations.servicesHealth();
        int up = (int) services.stream().filter(s -> "UP".equals(s.status())).count();
        Optional<List<QueueDepth>> dlqs = operations.deadLetterQueues();
        long failed = dlqs.map(list -> list.stream().mapToLong(QueueDepth::messages).sum()).orElse(0L);
        return new SystemHealth(up, services.size(), services, dlqs.isPresent(), failed, dlqs.orElse(List.of()),
                Instant.now());
    }

    @Override
    public Overview overview() {
        List<String> unavailable = new ArrayList<>();
        FleetStatus fleet = null;
        List<ZoneStatus> zones = null;
        try {
            fleet = datamarts.fleet();
            zones = datamarts.zones();
        } catch (DependencyUnavailableException e) {
            LOG.warn("Data marts no disponibles: el dashboard muestra solo indicadores en tiempo real");
            unavailable.add("datamarts");
        }
        OrdersSummary orders = orders();
        if (!orders.maintenance().available()) {
            unavailable.add("maintenance");
        }
        if (!orders.relocation().available()) {
            unavailable.add("relocation");
        }
        SystemHealth health = health();
        if (!health.deadLettersAvailable()) {
            unavailable.add("rabbitmq-management");
        }
        return new Overview(fleet, zones, orders, health, unavailable, Instant.now());
    }

    private static int clampHours(int hours) {
        return Math.max(1, Math.min(hours, MAX_HOURS));
    }
}
