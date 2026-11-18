package com.urbanmove.history;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.urbanmove.common.messaging.EventEnvelope;
import com.urbanmove.history.domain.model.HistoryEntry;
import com.urbanmove.history.domain.model.HistoryEntry.Category;
import com.urbanmove.history.infrastructure.adapter.in.messaging.AllEventsListener;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HistoryMappingTest {

    private final AllEventsListener listener = new AllEventsListener(null, null, new ObjectMapper());

    @Test
    void rideFinishedIsIndexedByUserVehicleDestinationAndRide() {
        EventEnvelope event = new EventEnvelope("e1", "RideFinished", "1.0", "rides", "c1",
                "2026-09-10T14:35:00Z", Map.of("rideId", "r1", "userId", "u1", "vehicleId", "v1",
                "originZoneId", "ZONE-1", "destinationZoneId", "ZONE-3"));

        HistoryEntry entry = listener.toEntry(event);

        assertEquals(Category.RIDE, entry.category());
        assertEquals("u1", entry.userId());
        assertEquals("v1", entry.vehicleId());
        assertEquals("ZONE-3", entry.zoneId());
        assertEquals("r1", entry.referenceId());
        assertEquals("c1", entry.correlationId());
    }

    @Test
    void categoriesCoverTheDomainEvents() {
        assertEquals(Category.RESERVATION, Category.of("ReservationExpired"));
        assertEquals(Category.MAINTENANCE, Category.of("VehicleWithdrawnForMaintenance"));
        assertEquals(Category.RELOCATION, Category.of("RelocationOrderCompleted"));
        assertEquals(Category.OTHER, Category.of("Desconocido"));
    }
}
