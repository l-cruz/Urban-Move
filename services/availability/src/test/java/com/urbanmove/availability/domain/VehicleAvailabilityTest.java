package com.urbanmove.availability.domain;

import com.urbanmove.availability.domain.model.InvalidTransitionException;
import com.urbanmove.availability.domain.model.VehicleAvailability;
import com.urbanmove.availability.domain.model.VehicleState;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VehicleAvailabilityTest {

    private final UUID user = UUID.randomUUID();

    private VehicleAvailability newBike() {
        return VehicleAvailability.register(UUID.randomUUID(), "BIKE", "ZONE-1");
    }

    @Test
    void fullUserFlowReserveRideAndFinishInAnotherZone() {
        VehicleAvailability v = newBike();
        UUID reservation = UUID.randomUUID();

        v.reserve(user, reservation);
        assertEquals(VehicleState.RESERVED, v.getState());

        v.startRide(user);
        assertEquals(VehicleState.IN_USE, v.getState());
        assertNull(v.getReservationId());

        v.finishRide("ZONE-3");
        assertEquals(VehicleState.AVAILABLE, v.getState());
        assertEquals("ZONE-3", v.getZoneId());
    }

    @Test
    void cannotReserveTwice() {
        VehicleAvailability v = newBike();
        v.reserve(user, UUID.randomUUID());
        assertThrows(InvalidTransitionException.class, () -> v.reserve(UUID.randomUUID(), UUID.randomUUID()));
    }

    @Test
    void anotherUserCannotStartARideOnAReservedVehicle() {
        VehicleAvailability v = newBike();
        v.reserve(user, UUID.randomUUID());
        assertThrows(InvalidTransitionException.class, () -> v.startRide(UUID.randomUUID()));
    }

    @Test
    void releasingAnOldReservationDoesNotFreeTheCurrentOne() {
        VehicleAvailability v = newBike();
        v.reserve(user, UUID.randomUUID());
        assertThrows(InvalidTransitionException.class, () -> v.releaseReservation(UUID.randomUUID()));
        assertEquals(VehicleState.RESERVED, v.getState());
    }

    @Test
    void fullMaintenanceFlow() {
        VehicleAvailability v = newBike();
        v.markLowBattery();
        v.withdraw();
        v.maintenanceStatus(VehicleState.CHARGING);
        v.maintenanceStatus(VehicleState.READY_FOR_SERVICE);
        v.returnToService("ZONE-2");

        assertEquals(VehicleState.AVAILABLE, v.getState());
        assertEquals("ZONE-2", v.getZoneId());
    }

    @Test
    void lowBatteryDuringRideKeepsLowBatteryAfterFinishingButUpdatesZone() {
        VehicleAvailability v = newBike();
        v.startRide(user);
        v.markLowBattery();
        v.finishRide("ZONE-4");

        assertEquals(VehicleState.LOW_BATTERY, v.getState());
        assertEquals("ZONE-4", v.getZoneId());
    }

    @Test
    void cannotSkipMaintenanceSteps() {
        VehicleAvailability v = newBike();
        assertThrows(InvalidTransitionException.class, () -> v.maintenanceStatus(VehicleState.CHARGING));
        assertThrows(InvalidTransitionException.class, () -> v.returnToService(null));
    }

    @Test
    void vehicleInUseCannotBeRetired() {
        VehicleAvailability v = newBike();
        v.startRide(user);
        assertThrows(InvalidTransitionException.class, v::retire);
    }
}
