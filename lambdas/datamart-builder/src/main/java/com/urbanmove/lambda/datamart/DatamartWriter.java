package com.urbanmove.lambda.datamart;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Escritura idempotente en los data marts (esquema dm de la base datamarts).
 * Todas las sentencias son upserts: reejecutar la misma ventana deja el mismo resultado.
 */
final class DatamartWriter {

    record Deficit(String zoneId, int available, int demandAttempts) { }

    private final Connection connection;

    DatamartWriter(Connection connection) {
        this.connection = connection;
    }

    void write(Aggregator.Result r) throws SQLException {
        connection.setAutoCommit(false);
        try {
            writeDemand(r.demand);
            writeRides(r.rides);
            writeFleet(r.fleet);
            writeMaintenance(r.maintenance);
            connection.commit();
        } catch (SQLException e) {
            connection.rollback();
            throw e;
        }
    }

    private void writeDemand(Map<Aggregator.DemandKey, Aggregator.DemandValue> demand) throws SQLException {
        String sql = "INSERT INTO dm.demand_zone_hour(hour_start, zone_id, vehicle_type, reservation_attempts, "
                + "rides_started, updated_at) VALUES (?,?,?,?,?, now()) "
                + "ON CONFLICT (hour_start, zone_id, vehicle_type) DO UPDATE SET "
                + "reservation_attempts = EXCLUDED.reservation_attempts, rides_started = EXCLUDED.rides_started, "
                + "updated_at = now()";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (var e : demand.entrySet()) {
                ps.setTimestamp(1, Timestamp.from(e.getKey().hour()));
                ps.setString(2, e.getKey().zoneId());
                ps.setString(3, e.getKey().vehicleType());
                ps.setLong(4, e.getValue().reservationAttempts());
                ps.setLong(5, e.getValue().ridesStarted());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void writeRides(Map<Aggregator.RideKey, Aggregator.RideValue> rides) throws SQLException {
        String sql = "INSERT INTO dm.rides_od_hour(hour_start, origin_zone_id, destination_zone_id, vehicle_type, "
                + "rides, total_duration_seconds, updated_at) VALUES (?,?,?,?,?,?, now()) "
                + "ON CONFLICT (hour_start, origin_zone_id, destination_zone_id, vehicle_type) DO UPDATE SET "
                + "rides = EXCLUDED.rides, total_duration_seconds = EXCLUDED.total_duration_seconds, "
                + "updated_at = now()";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (var e : rides.entrySet()) {
                ps.setTimestamp(1, Timestamp.from(e.getKey().hour()));
                ps.setString(2, e.getKey().originZoneId());
                ps.setString(3, e.getKey().destinationZoneId());
                ps.setString(4, e.getKey().vehicleType());
                ps.setLong(5, e.getValue().rides());
                ps.setLong(6, e.getValue().totalDurationSeconds());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    /** Último evento gana: solo se aplica si es más reciente que el estado guardado. */
    private void writeFleet(List<Aggregator.FleetUpdate> updates) throws SQLException {
        String sql = "INSERT INTO dm.fleet_vehicle_state(vehicle_id, vehicle_type, zone_id, state, updated_at, "
                + "last_event_id) VALUES (?,?,?,?,?,?) "
                + "ON CONFLICT (vehicle_id) DO UPDATE SET "
                + "vehicle_type = CASE WHEN EXCLUDED.vehicle_type = 'UNKNOWN' THEN dm.fleet_vehicle_state.vehicle_type "
                + "ELSE EXCLUDED.vehicle_type END, "
                + "zone_id = CASE WHEN EXCLUDED.zone_id = 'UNKNOWN' THEN dm.fleet_vehicle_state.zone_id "
                + "ELSE EXCLUDED.zone_id END, "
                + "state = EXCLUDED.state, updated_at = EXCLUDED.updated_at, last_event_id = EXCLUDED.last_event_id "
                + "WHERE dm.fleet_vehicle_state.updated_at < EXCLUDED.updated_at";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            for (Aggregator.FleetUpdate u : updates) {
                ps.setString(1, u.vehicleId());
                ps.setString(2, u.vehicleType());
                ps.setString(3, u.zoneId());
                ps.setString(4, u.state());
                ps.setTimestamp(5, Timestamp.from(u.ts()));
                ps.setString(6, u.eventId());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void writeMaintenance(List<Aggregator.MaintenanceEvent> events) throws SQLException {
        String open = "INSERT INTO dm.maintenance_episode(vehicle_id, withdrawn_at, zone_id, reason) "
                + "VALUES (?,?,?,?) ON CONFLICT (vehicle_id, withdrawn_at) DO NOTHING";
        String close = "UPDATE dm.maintenance_episode SET returned_at = ? WHERE vehicle_id = ? "
                + "AND returned_at IS NULL AND withdrawn_at <= ?";
        try (PreparedStatement psOpen = connection.prepareStatement(open);
             PreparedStatement psClose = connection.prepareStatement(close)) {
            for (Aggregator.MaintenanceEvent e : events) {
                if ("WITHDRAWN".equals(e.type())) {
                    psOpen.setString(1, e.vehicleId());
                    psOpen.setTimestamp(2, Timestamp.from(e.ts()));
                    psOpen.setString(3, e.zoneId());
                    psOpen.setString(4, e.reason());
                    psOpen.executeUpdate();
                } else {
                    psClose.setTimestamp(1, Timestamp.from(e.ts()));
                    psClose.setString(2, e.vehicleId());
                    psClose.setTimestamp(3, Timestamp.from(e.ts()));
                    psClose.executeUpdate();
                }
            }
        }
    }

    /** Zonas en déficit según la vista dm.v_zone_status (regla: &lt;3 disponibles y &gt;10 intentos). */
    List<Deficit> findDeficits() throws SQLException {
        List<Deficit> result = new ArrayList<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(
                     "SELECT zone_id, available, demand_attempts FROM dm.v_zone_status WHERE status = 'DEFICIT'")) {
            while (rs.next()) {
                result.add(new Deficit(rs.getString(1), rs.getInt(2), rs.getInt(3)));
            }
        }
        return result;
    }

    /** Zona con más recursos disponibles entre las que están en exceso; null si no hay ninguna. */
    String findSurplusZone() throws SQLException {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT zone_id FROM dm.v_zone_status WHERE status = 'SURPLUS' "
                     + "ORDER BY available DESC LIMIT 1")) {
            return rs.next() ? rs.getString(1) : null;
        }
    }
}
