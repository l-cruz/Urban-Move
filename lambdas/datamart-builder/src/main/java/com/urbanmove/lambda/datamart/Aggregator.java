package com.urbanmove.lambda.datamart;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lógica pura de agregación (sin S3 ni JDBC) para poder testearla.
 * Convierte eventos de la capa trusted en filas de los data marts.
 *
 * <p>Eventos de flota procesados: {@code VehiclePurchased}, {@code VehicleReserved},
 * {@code ReservationCancelled}, {@code ReservationExpired}, {@code RideStarted},
 * {@code RideFinished}, {@code VehicleBatteryLow}, {@code VehicleWithdrawnForMaintenance},
 * {@code VehicleReturnedToService}, {@code VehicleMaintenanceStatusChanged},
 * {@code VehicleRetired} y {@code RelocationOrderCompleted}.
 */
final class Aggregator {

    static final String UNKNOWN = "UNKNOWN";

    record DemandKey(Instant hour, String zoneId, String vehicleType) { }

    record DemandValue(long reservationAttempts, long ridesStarted) { }

    record RideKey(Instant hour, String originZoneId, String destinationZoneId, String vehicleType) { }

    record RideValue(long rides, long totalDurationSeconds) { }

    record FleetUpdate(String vehicleId, String vehicleType, String zoneId, String state, Instant ts,
                       String eventId) { }

    /** type: WITHDRAWN o RETURNED. */
    record MaintenanceEvent(String type, String vehicleId, String zoneId, String reason, Instant ts) { }

    static final class Result {
        final Map<DemandKey, DemandValue> demand = new LinkedHashMap<>();
        final Map<RideKey, RideValue> rides = new LinkedHashMap<>();
        final List<FleetUpdate> fleet = new ArrayList<>();
        final List<MaintenanceEvent> maintenance = new ArrayList<>();
    }

    private Aggregator() { }

    static Result aggregate(List<JsonNode> events) {
        Result result = new Result();
        List<JsonNode> ordered = new ArrayList<>(events);
        ordered.sort(Comparator.comparing(e -> Instant.parse(e.get("timestamp").asText())));

        for (JsonNode e : ordered) {
            String type = e.get("eventType").asText();
            Instant ts = Instant.parse(e.get("timestamp").asText());
            Instant hour = ts.truncatedTo(ChronoUnit.HOURS);
            String eventId = e.get("eventId").asText();
            JsonNode p = e.path("payload");

            switch (type) {
                case "VehiclePurchased" -> result.fleet.add(fleet(p, p.path("zoneId"), "AVAILABLE", ts, eventId));
                case "VehicleReserved" -> {
                    addDemand(result, hour, text(p, "zoneId"), text(p, "vehicleType"), 1, 0);
                    result.fleet.add(fleet(p, p.path("zoneId"), "RESERVED", ts, eventId));
                }
                case "ReservationCancelled", "ReservationExpired" ->
                        result.fleet.add(fleet(p, p.path("zoneId"), "AVAILABLE", ts, eventId));
                case "RideStarted" -> {
                    addDemand(result, hour, text(p, "originZoneId"), text(p, "vehicleType"), 0, 1);
                    result.fleet.add(fleet(p, p.path("originZoneId"), "IN_USE", ts, eventId));
                }
                case "RideFinished" -> {
                    RideKey key = new RideKey(hour, text(p, "originZoneId"), text(p, "destinationZoneId"),
                            text(p, "vehicleType"));
                    RideValue old = result.rides.getOrDefault(key, new RideValue(0, 0));
                    result.rides.put(key, new RideValue(old.rides() + 1,
                            old.totalDurationSeconds() + p.path("durationSeconds").asLong(0)));
                    result.fleet.add(fleet(p, p.path("destinationZoneId"), "AVAILABLE", ts, eventId));
                }
                case "VehicleBatteryLow" -> result.fleet.add(fleet(p, p.path("zoneId"), "LOW_BATTERY", ts, eventId));
                case "VehicleWithdrawnForMaintenance" -> {
                    result.fleet.add(fleet(p, p.path("zoneId"), "WITHDRAWN", ts, eventId));
                    result.maintenance.add(new MaintenanceEvent("WITHDRAWN", text(p, "vehicleId"),
                            text(p, "zoneId"), text(p, "reason"), ts));
                }
                case "VehicleReturnedToService" -> {
                    result.fleet.add(fleet(p, p.path("zoneId"), "AVAILABLE", ts, eventId));
                    result.maintenance.add(new MaintenanceEvent("RETURNED", text(p, "vehicleId"),
                            text(p, "zoneId"), null, ts));
                }
                case "VehicleMaintenanceStatusChanged" ->
                        result.fleet.add(fleet(p, p.path("zoneId"), text(p, "state"), ts, eventId));
                case "VehicleRetired" ->
                        result.fleet.add(fleet(p, p.path("zoneId"), "RETIRED", ts, eventId));
                case "RelocationOrderCompleted" -> {
                    for (JsonNode id : p.path("vehicleIds")) {
                        result.fleet.add(new FleetUpdate(id.asText(), UNKNOWN, text(p, "targetZoneId"),
                                "AVAILABLE", ts, eventId));
                    }
                }
                default -> { /* otros eventos no alimentan estos data marts */ }
            }
        }
        return result;
    }

    private static void addDemand(Result r, Instant hour, String zone, String vehicleType, long attempts,
                                  long started) {
        DemandKey key = new DemandKey(hour, zone, vehicleType);
        DemandValue old = r.demand.getOrDefault(key, new DemandValue(0, 0));
        r.demand.put(key, new DemandValue(old.reservationAttempts() + attempts, old.ridesStarted() + started));
    }

    private static FleetUpdate fleet(JsonNode p, JsonNode zone, String state, Instant ts, String eventId) {
        return new FleetUpdate(text(p, "vehicleId"), text(p, "vehicleType"), zone.asText(UNKNOWN), state, ts,
                eventId);
    }

    private static String text(JsonNode p, String field) {
        JsonNode n = p.path(field);
        return n.isMissingNode() || n.isNull() ? UNKNOWN : n.asText();
    }
}
