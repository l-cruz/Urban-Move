package com.urbanmove.rides.domain;

import com.urbanmove.rides.domain.model.Ride;
import com.urbanmove.rides.domain.model.RideStatus;
import com.urbanmove.rides.domain.model.Tariff;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RideTest {

    private Ride newRide(String type) {
        return Ride.start(UUID.randomUUID(), UUID.randomUUID(), type, "ZONE-1", null);
    }

    @Test
    void finishingComputesDurationCostAndDestination() {
        Ride ride = newRide("SCOOTER");
        ride.finish("ZONE-2", true, ride.getStartedAt().plusSeconds(600));

        assertEquals(RideStatus.FINISHED, ride.getStatus());
        assertEquals("ZONE-2", ride.getDestinationZoneId());
        assertEquals(600L, ride.getDurationSeconds());
        assertEquals(new BigDecimal("3.00"), ride.getCost()); // 1.00 + 10 min x 0.20
    }

    @Test
    void cannotFinishTwice() {
        Ride ride = newRide("BIKE");
        ride.finish("ZONE-2", true, ride.getStartedAt().plusSeconds(60));
        assertThrows(IllegalStateException.class, () -> ride.finish("ZONE-3", true, ride.getStartedAt()));
    }

    @Test
    void destinationIsMandatory() {
        Ride ride = newRide("BIKE");
        assertThrows(IllegalArgumentException.class, () -> ride.finish(" ", true, ride.getStartedAt()));
    }

    @Test
    void tariffChargesEveryStartedMinuteWithAMinimumOfOne() {
        assertEquals(new BigDecimal("1.10"), Tariff.cost("BIKE", 0));
        assertEquals(new BigDecimal("1.20"), Tariff.cost("BIKE", 61));
        assertEquals(new BigDecimal("1.15"), Tariff.cost("UNKNOWN", 30));
    }
}
