package com.urbanmove.lambda.datamart;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AggregatorTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static JsonNode event(String id, String type, String ts, String payload) throws Exception {
        return MAPPER.readTree("{\"eventId\":\"" + id + "\",\"eventType\":\"" + type + "\",\"timestamp\":\"" + ts
                + "\",\"source\":\"test\",\"schemaVersion\":\"1.0\",\"correlationId\":\"c\",\"payload\":" + payload + "}");
    }

    @Test
    void countsDemandPerZoneAndHour() throws Exception {
        var result = Aggregator.aggregate(List.of(
                event("1", "VehicleReserved", "2026-09-10T10:05:00Z", "{\"zoneId\":\"Z1\",\"vehicleId\":\"v1\"}"),
                event("2", "VehicleReserved", "2026-09-10T10:20:00Z", "{\"zoneId\":\"Z1\",\"vehicleId\":\"v2\"}"),
                event("3", "RideStarted", "2026-09-10T10:30:00Z",
                        "{\"originZoneId\":\"Z1\",\"vehicleId\":\"v1\",\"vehicleType\":\"SCOOTER\"}")));
        var key = new Aggregator.DemandKey(Instant.parse("2026-09-10T10:00:00Z"), "Z1", "UNKNOWN");
        assertEquals(2, result.demand.get(key).reservationAttempts());
        assertEquals(1, result.demand.values().stream().mapToLong(Aggregator.DemandValue::ridesStarted).sum());
    }

    @Test
    void aggregatesRideDurationsByOriginDestination() throws Exception {
        var result = Aggregator.aggregate(List.of(
                event("1", "RideFinished", "2026-09-10T10:05:00Z",
                        "{\"vehicleId\":\"v1\",\"originZoneId\":\"A\",\"destinationZoneId\":\"B\","
                                + "\"vehicleType\":\"BIKE\",\"durationSeconds\":600}"),
                event("2", "RideFinished", "2026-09-10T10:45:00Z",
                        "{\"vehicleId\":\"v2\",\"originZoneId\":\"A\",\"destinationZoneId\":\"B\","
                                + "\"vehicleType\":\"BIKE\",\"durationSeconds\":300}")));
        var value = result.rides.values().iterator().next();
        assertEquals(2, value.rides());
        assertEquals(900, value.totalDurationSeconds());
    }

    @Test
    void fleetStateFollowsEventOrderNotArrivalOrder() throws Exception {
        var result = Aggregator.aggregate(List.of(
                event("2", "ReservationExpired", "2026-09-10T10:20:00Z", "{\"vehicleId\":\"v1\",\"zoneId\":\"Z1\"}"),
                event("1", "VehicleReserved", "2026-09-10T10:05:00Z", "{\"vehicleId\":\"v1\",\"zoneId\":\"Z1\"}")));
        assertEquals("RESERVED", result.fleet.get(0).state());
        assertEquals("AVAILABLE", result.fleet.get(1).state());
    }

    @Test
    void withdrawalAndReturnProduceMaintenanceEvents() throws Exception {
        var result = Aggregator.aggregate(List.of(
                event("1", "VehicleWithdrawnForMaintenance", "2026-09-10T10:00:00Z",
                        "{\"vehicleId\":\"v1\",\"zoneId\":\"Z1\",\"reason\":\"LOW_BATTERY\"}"),
                event("2", "VehicleReturnedToService", "2026-09-10T12:00:00Z",
                        "{\"vehicleId\":\"v1\",\"zoneId\":\"Z1\"}")));
        assertEquals(List.of("WITHDRAWN", "RETURNED"),
                result.maintenance.stream().map(Aggregator.MaintenanceEvent::type).toList());
    }

    @Test
    void maintenanceStatusChangeSetsChargingState() throws Exception {
        var result = Aggregator.aggregate(List.of(
                event("1", "VehicleMaintenanceStatusChanged", "2026-09-10T11:00:00Z",
                        "{\"vehicleId\":\"v1\",\"vehicleType\":\"SCOOTER\",\"zoneId\":\"Z2\","
                                + "\"orderId\":\"o1\",\"orderType\":\"CHARGE\",\"reason\":\"LOW_BATTERY\","
                                + "\"state\":\"CHARGING\"}")));
        assertEquals(1, result.fleet.size());
        assertEquals("CHARGING", result.fleet.get(0).state());
        assertEquals("Z2", result.fleet.get(0).zoneId());
    }

    @Test
    void retiredVehicleIsRetired() throws Exception {
        var result = Aggregator.aggregate(List.of(
                event("1", "VehicleRetired", "2026-09-10T11:00:00Z",
                        "{\"vehicleId\":\"v2\",\"vehicleType\":\"BIKE\",\"zoneId\":\"Z3\","
                                + "\"reason\":\"DAMAGED\"}")));
        assertEquals(1, result.fleet.size());
        assertEquals("RETIRED", result.fleet.get(0).state());
        assertEquals("Z3", result.fleet.get(0).zoneId());
    }

    @Test
    void relocationMovesEveryVehicleToTargetZone() throws Exception {
        var result = Aggregator.aggregate(List.of(
                event("1", "RelocationOrderCompleted", "2026-09-10T12:00:00Z",
                        "{\"orderId\":\"ord-1\",\"sourceZoneId\":\"Z1\",\"targetZoneId\":\"Z2\","
                                + "\"vehiclesMoved\":2,\"vehicleIds\":[\"v10\",\"v11\"],"
                                + "\"completedAt\":\"2026-09-10T12:00:00Z\",\"delaySeconds\":300,"
                                + "\"assignedTo\":\"equipo-norte\"}")));
        assertEquals(2, result.fleet.size());
        assertEquals("Z2", result.fleet.get(0).zoneId());
        assertEquals("Z2", result.fleet.get(1).zoneId());
        assertEquals("AVAILABLE", result.fleet.get(0).state());
        assertEquals("AVAILABLE", result.fleet.get(1).state());
        assertEquals(Aggregator.UNKNOWN, result.fleet.get(0).vehicleType());
        assertEquals(Aggregator.UNKNOWN, result.fleet.get(1).vehicleType());
    }
}
