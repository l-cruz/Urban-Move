package com.urbanmove.history.infrastructure.adapter.out.persistence;

import com.urbanmove.history.domain.model.HistoryEntry;
import com.urbanmove.history.domain.model.HistoryEntry.Category;
import com.urbanmove.history.domain.port.out.HistoryRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Adaptador JDBC (sin JPA: el historial es append-only y guarda el payload como JSONB, que JDBC maneja con un
 * simple cast).
 */
@Component
public class JdbcHistoryRepository implements HistoryRepository {

    /** Columnas por las que se permite buscar (evita construir SQL con texto arbitrario). */
    private static final Set<String> SEARCHABLE = Set.of("user_id", "vehicle_id", "correlation_id");

    private static final String SELECT = "SELECT event_id, event_type, source, category, correlation_id, "
            + "occurred_at, user_id, vehicle_id, zone_id, reference_id, payload::text AS payload FROM history_events ";

    private static final RowMapper<HistoryEntry> MAPPER = (rs, i) -> new HistoryEntry(
            rs.getString("event_id"), rs.getString("event_type"), rs.getString("source"),
            Category.valueOf(rs.getString("category")), rs.getString("correlation_id"),
            rs.getTimestamp("occurred_at").toInstant(), rs.getString("user_id"), rs.getString("vehicle_id"),
            rs.getString("zone_id"), rs.getString("reference_id"), rs.getString("payload"));

    private final JdbcTemplate jdbc;

    public JdbcHistoryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void insertIfAbsent(HistoryEntry e) {
        jdbc.update("INSERT INTO history_events (event_id, event_type, source, category, correlation_id, occurred_at, "
                        + "user_id, vehicle_id, zone_id, reference_id, payload) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?::jsonb) ON CONFLICT (event_id) DO NOTHING",
                e.eventId(), e.eventType(), e.source(), e.category().name(), e.correlationId(),
                Timestamp.from(e.occurredAt()), e.userId(), e.vehicleId(), e.zoneId(), e.referenceId(),
                e.payloadJson());
    }

    @Override
    public List<HistoryEntry> find(String column, String value, Category category, int limit) {
        if (!SEARCHABLE.contains(column)) {
            throw new IllegalArgumentException("Columna de búsqueda no permitida: " + column);
        }
        List<Object> args = new ArrayList<>(List.of(value));
        String sql = SELECT + "WHERE " + column + " = ?";
        if (category != null) {
            sql += " AND category = ?";
            args.add(category.name());
        }
        sql += " ORDER BY occurred_at DESC LIMIT ?";
        args.add(limit);
        return jdbc.query(sql, MAPPER, args.toArray());
    }

    @Override
    public List<HistoryEntry> recent(Category category, String eventType, int limit) {
        List<Object> args = new ArrayList<>();
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1 = 1");
        if (category != null) {
            sql.append(" AND category = ?");
            args.add(category.name());
        }
        if (eventType != null && !eventType.isBlank()) {
            sql.append(" AND event_type = ?");
            args.add(eventType);
        }
        sql.append(" ORDER BY occurred_at DESC LIMIT ?");
        args.add(limit);
        return jdbc.query(sql.toString(), MAPPER, args.toArray());
    }
}
