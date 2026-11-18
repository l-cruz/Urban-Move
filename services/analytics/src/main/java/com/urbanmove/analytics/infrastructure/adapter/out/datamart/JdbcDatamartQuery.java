package com.urbanmove.analytics.infrastructure.adapter.out.datamart;

import com.urbanmove.analytics.domain.model.AnalyticsModels.DemandRow;
import com.urbanmove.analytics.domain.model.AnalyticsModels.DowntimeByReason;
import com.urbanmove.analytics.domain.model.AnalyticsModels.FleetStatus;
import com.urbanmove.analytics.domain.model.AnalyticsModels.HourlyDemand;
import com.urbanmove.analytics.domain.model.AnalyticsModels.MaintenanceDowntime;
import com.urbanmove.analytics.domain.model.AnalyticsModels.OriginDestination;
import com.urbanmove.analytics.domain.model.AnalyticsModels.VehicleOut;
import com.urbanmove.analytics.domain.model.AnalyticsModels.ZoneFleet;
import com.urbanmove.analytics.domain.model.AnalyticsModels.ZoneStatus;
import com.urbanmove.analytics.domain.port.out.DatamartQuery;
import com.urbanmove.common.error.DependencyUnavailableException;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Adaptador JDBC de solo lectura sobre los data marts (datamarts/*.sql). Todas las consultas usan parámetros
 * (nunca concatenan texto del cliente).
 */
@Component
public class JdbcDatamartQuery implements DatamartQuery {

    private static final List<String> STATES = List.of("AVAILABLE", "RESERVED", "IN_USE", "LOW_BATTERY",
            "WITHDRAWN", "CHARGING", "REPAIRING", "READY_FOR_SERVICE", "RETIRED");

    private final JdbcTemplate jdbc;

    public JdbcDatamartQuery(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public FleetStatus fleet() {
        return guarded(() -> {
            Map<String, Long> byState = new LinkedHashMap<>();
            STATES.forEach(s -> byState.put(s, 0L));
            jdbc.query("SELECT state, COUNT(*) AS n FROM dm.fleet_vehicle_state GROUP BY state",
                    rs -> {
                        byState.put(rs.getString("state"), rs.getLong("n"));
                    });
            List<ZoneFleet> byZone = jdbc.query(
                    "SELECT zone_id, vehicle_type, state, vehicles FROM dm.v_fleet_zone_status "
                            + "ORDER BY zone_id, vehicle_type, state",
                    (rs, i) -> new ZoneFleet(rs.getString("zone_id"), rs.getString("vehicle_type"),
                            rs.getString("state"), rs.getLong("vehicles")));
            return new FleetStatus(byState, byZone);
        });
    }

    @Override
    public List<DemandRow> demand(int hours, String zoneId, String vehicleType) {
        return guarded(() -> {
            List<Object> args = new ArrayList<>(List.of(hours));
            StringBuilder sql = new StringBuilder("SELECT hour_start, zone_id, vehicle_type, reservation_attempts, "
                    + "rides_started FROM dm.demand_zone_hour WHERE hour_start >= now() - make_interval(hours => ?)");
            if (zoneId != null && !zoneId.isBlank()) {
                sql.append(" AND zone_id = ?");
                args.add(zoneId);
            }
            if (vehicleType != null && !vehicleType.isBlank()) {
                sql.append(" AND vehicle_type = ?");
                args.add(vehicleType);
            }
            sql.append(" ORDER BY hour_start, zone_id, vehicle_type");
            return jdbc.query(sql.toString(), (rs, i) -> new DemandRow(rs.getTimestamp("hour_start").toInstant(),
                    rs.getString("zone_id"), rs.getString("vehicle_type"), rs.getLong("reservation_attempts"),
                    rs.getLong("rides_started")), args.toArray());
        });
    }

    @Override
    public List<HourlyDemand> demandByHour(int hours) {
        return guarded(() -> jdbc.query(
                "SELECT hour_start, vehicle_type, SUM(reservation_attempts) AS attempts, SUM(rides_started) AS rides "
                        + "FROM dm.demand_zone_hour WHERE hour_start >= now() - make_interval(hours => ?) "
                        + "GROUP BY hour_start, vehicle_type ORDER BY hour_start, vehicle_type",
                (rs, i) -> new HourlyDemand(rs.getTimestamp("hour_start").toInstant(), rs.getString("vehicle_type"),
                        rs.getLong("attempts"), rs.getLong("rides")), hours));
    }

    @Override
    public List<ZoneStatus> zones() {
        return guarded(() -> jdbc.query(
                "SELECT zone_id, available, demand_attempts, status FROM dm.v_zone_status "
                        + "ORDER BY CASE status WHEN 'DEFICIT' THEN 0 WHEN 'SURPLUS' THEN 2 ELSE 1 END, zone_id",
                (rs, i) -> new ZoneStatus(rs.getString("zone_id"), rs.getInt("available"),
                        rs.getInt("demand_attempts"), rs.getString("status"))));
    }

    @Override
    public List<OriginDestination> topOriginDestinations(int limit) {
        return guarded(() -> jdbc.query(
                "SELECT origin_zone_id, destination_zone_id, rides, avg_duration_min FROM dm.v_rides_od "
                        + "ORDER BY rides DESC LIMIT ?",
                (rs, i) -> new OriginDestination(rs.getString("origin_zone_id"), rs.getString("destination_zone_id"),
                        rs.getLong("rides"), rs.getBigDecimal("avg_duration_min")), limit));
    }

    @Override
    public MaintenanceDowntime maintenanceDowntime() {
        return guarded(() -> {
            Map<String, Object> totals = jdbc.queryForMap("SELECT COUNT(*) AS episodes, "
                    + "COUNT(*) FILTER (WHERE still_out) AS still_out, AVG(hours_out_of_service) AS avg_hours "
                    + "FROM dm.v_maintenance_downtime");
            List<DowntimeByReason> byReason = jdbc.query(
                    "SELECT COALESCE(reason, 'UNKNOWN') AS reason, COUNT(*) AS episodes, "
                            + "AVG(hours_out_of_service) AS avg_hours FROM dm.v_maintenance_downtime "
                            + "GROUP BY 1 ORDER BY 2 DESC",
                    (rs, i) -> new DowntimeByReason(rs.getString("reason"), rs.getLong("episodes"),
                            rs.getDouble("avg_hours")));
            List<VehicleOut> out = jdbc.query(
                    "SELECT vehicle_id, reason, withdrawn_at, hours_out_of_service FROM dm.v_maintenance_downtime "
                            + "WHERE still_out ORDER BY withdrawn_at LIMIT 50",
                    (rs, i) -> new VehicleOut(rs.getString("vehicle_id"), rs.getString("reason"),
                            toInstant(rs.getTimestamp("withdrawn_at")), rs.getDouble("hours_out_of_service")));
            Number avg = (Number) totals.get("avg_hours");
            return new MaintenanceDowntime(((Number) totals.get("episodes")).longValue(),
                    ((Number) totals.get("still_out")).longValue(), avg == null ? null : avg.doubleValue(),
                    byReason, out);
        });
    }

    private static java.time.Instant toInstant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }

    /** Un fallo de la base de datos de analítica se traduce a 503, sin filtrar detalles de SQL al cliente. */
    private static <T> T guarded(Supplier<T> query) {
        try {
            return query.get();
        } catch (DataAccessException e) {
            throw new DependencyUnavailableException("datamarts", e);
        }
    }
}
