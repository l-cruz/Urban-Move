package com.urbanmove.rides.application;

import com.urbanmove.common.error.DependencyUnavailableException;
import com.urbanmove.rides.application.usecase.RideService;
import com.urbanmove.rides.domain.model.ParkingCheck;
import com.urbanmove.rides.domain.model.Ride;
import com.urbanmove.rides.domain.model.RideStatus;
import com.urbanmove.rides.domain.model.VehicleSnapshot;
import com.urbanmove.rides.domain.port.out.RideEventPublisher;
import com.urbanmove.rides.domain.port.out.RideRepository;
import com.urbanmove.rides.domain.port.out.VehicleAvailabilityQuery;
import com.urbanmove.rides.domain.port.out.ZoneCatalogQuery;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RideServiceTest {

    private RideRepository repository;
    private RideEventPublisher events;
    private VehicleAvailabilityQuery availability;
    private ZoneCatalogQuery zones;
    private SimpleMeterRegistry metrics;
    private RideService service;

    private final UUID user = UUID.randomUUID();
    private final UUID vehicle = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(RideRepository.class);
        events = Mockito.mock(RideEventPublisher.class);
        availability = Mockito.mock(VehicleAvailabilityQuery.class);
        zones = Mockito.mock(ZoneCatalogQuery.class);
        metrics = new SimpleMeterRegistry();
        service = new RideService(repository, events, availability, zones, metrics);
        when(repository.save(any(Ride.class))).thenAnswer(inv -> inv.getArgument(0));
        when(repository.findInProgressByUserId(user)).thenReturn(Optional.empty());
    }

    private void vehicleState(String state, UUID reservedBy) {
        when(availability.find(vehicle)).thenReturn(Optional.of(
                new VehicleSnapshot(vehicle, "BIKE", "ZONE-1", state, reservedBy, UUID.randomUUID())));
    }

    @Test
    void startsRideOnVehicleReservedByTheSameUserAndKeepsTheReservation() {
        vehicleState("RESERVED", user);

        Ride ride = service.startRide(user, vehicle);

        assertEquals(RideStatus.IN_PROGRESS, ride.getStatus());
        assertEquals("ZONE-1", ride.getOriginZoneId());
        verify(events).publishRideStarted(ride);
    }

    @Test
    void cannotStartRideOnVehicleReservedByAnotherUser() {
        vehicleState("RESERVED", UUID.randomUUID());

        assertThrows(IllegalStateException.class, () -> service.startRide(user, vehicle));
        verify(events, never()).publishRideStarted(any());
    }

    @Test
    void finishingInAForbiddenZoneIsRejected() {
        Ride ride = Ride.start(user, vehicle, "BIKE", "ZONE-1", null);
        when(repository.findById(ride.getId())).thenReturn(Optional.of(ride));
        when(zones.checkParking("ZONE-7")).thenReturn(ParkingCheck.NOT_ALLOWED);

        assertThrows(IllegalArgumentException.class, () -> service.finishRide(ride.getId(), user, "ZONE-7"));
        assertEquals(RideStatus.IN_PROGRESS, ride.getStatus());
    }

    @Test
    void finishesRideEvenIfZoneCatalogIsDown() {
        Ride ride = Ride.start(user, vehicle, "BIKE", "ZONE-1", null);
        when(repository.findById(ride.getId())).thenReturn(Optional.of(ride));
        when(zones.checkParking("ZONE-2")).thenThrow(new DependencyUnavailableException("zone-catalog", null));

        Ride finished = service.finishRide(ride.getId(), user, "ZONE-2");

        assertEquals(RideStatus.FINISHED, finished.getStatus());
        assertFalse(finished.getDestinationValidated());
        verify(events).publishRideFinished(finished);
        assertEquals(1.0, metrics.counter("urbanmove_degraded_operations_total", "operation", "finish_ride",
                "dependency", "zone-catalog").count());
    }

    @Test
    void finishesRideWithValidatedZone() {
        Ride ride = Ride.start(user, vehicle, "BIKE", "ZONE-1", null);
        when(repository.findById(ride.getId())).thenReturn(Optional.of(ride));
        when(zones.checkParking("ZONE-2")).thenReturn(ParkingCheck.ALLOWED);

        assertTrue(service.finishRide(ride.getId(), user, "ZONE-2").getDestinationValidated());
    }

    @Test
    void onlyTheRiderCanFinishTheRide() {
        Ride ride = Ride.start(user, vehicle, "BIKE", "ZONE-1", null);
        when(repository.findById(ride.getId())).thenReturn(Optional.of(ride));

        assertThrows(SecurityException.class, () -> service.finishRide(ride.getId(), UUID.randomUUID(), "ZONE-2"));
    }
}
