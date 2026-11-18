package com.urbanmove.analytics.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Modelos de lectura de la analítica operacional (todos inmutables). */
public final class AnalyticsModels {

    private AnalyticsModels() { }

    /** Recursos por estado (total) y por zona/tipo/estado. Fuente: dm.fleet_vehicle_state. */
    public record FleetStatus(Map<String, Long> byState, List<ZoneFleet> byZone) { }

    public record ZoneFleet(String zoneId, String vehicleType, String state, long vehicles) { }

    /** Reservas intentadas y viajes iniciados por hora, zona y tipo. Fuente: dm.demand_zone_hour. */
    public record DemandRow(Instant hourStart, String zoneId, String vehicleType, long reservationAttempts,
                            long ridesStarted) { }

    /** Mismo dato agregado por franja horaria y tipo (todas las zonas). */
    public record HourlyDemand(Instant hourStart, String vehicleType, long reservationAttempts, long ridesStarted) { }

    /** Déficit/exceso por zona. Fuente: dm.v_zone_status (misma vista que usa la regla de recolocación). */
    public record ZoneStatus(String zoneId, int available, int demandAttempts, String status) { }

    /** Pares origen-destino más frecuentes. Fuente: dm.v_rides_od. */
    public record OriginDestination(String originZoneId, String destinationZoneId, long rides,
                                    BigDecimal avgDurationMinutes) { }

    /** Tiempo fuera de servicio. Fuente: dm.v_maintenance_downtime. */
    public record MaintenanceDowntime(long episodes, long stillOut, Double avgHoursOutOfService,
                                      List<DowntimeByReason> byReason, List<VehicleOut> vehiclesOut) { }

    public record DowntimeByReason(String reason, long episodes, Double avgHours) { }

    public record VehicleOut(String vehicleId, String reason, Instant withdrawnAt, Double hoursOutOfService) { }

    /** Órdenes por estado según cada servicio dueño. {@code available=false} si el servicio no respondió. */
    public record OrderStats(boolean available, Map<String, Long> byStatus) {
        public static OrderStats unavailable() {
            return new OrderStats(false, Map.of());
        }
    }

    public record OrdersSummary(OrderStats maintenance, OrderStats relocation) { }

    /** Salud técnica del sistema: servicios activos y eventos fallidos (mensajes en las DLQ). */
    public record SystemHealth(int servicesUp, int servicesTotal, List<ServiceHealth> services,
                               boolean deadLettersAvailable, long failedEvents, List<QueueDepth> deadLetterQueues,
                               Instant checkedAt) { }

    public record ServiceHealth(String name, String status, Long responseMs) { }

    public record QueueDepth(String queue, long messages) { }

    /**
     * Vista resumida para la portada del dashboard. Cada bloque es null si su fuente no está disponible: el
     * dashboard sigue mostrando el resto (degradación funcional).
     */
    public record Overview(FleetStatus fleet, List<ZoneStatus> zones, OrdersSummary orders, SystemHealth health,
                           List<String> unavailableSources, Instant generatedAt) { }
}
