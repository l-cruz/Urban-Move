package com.urbanmove.reservations.application;

import com.urbanmove.common.error.DependencyUnavailableException;
import com.urbanmove.reservations.application.usecase.ReservationService;
import com.urbanmove.reservations.domain.exception.VehicleAlreadyReservedException;
import com.urbanmove.reservations.domain.exception.VehicleNotAvailableException;
import com.urbanmove.reservations.domain.model.Reservation;
import com.urbanmove.reservations.domain.model.ReservationStatus;
import com.urbanmove.reservations.domain.model.VehicleSnapshot;
import com.urbanmove.reservations.domain.port.out.ReservationEventPublisher;
import com.urbanmove.reservations.domain.port.out.ReservationRepository;
import com.urbanmove.reservations.domain.port.out.VehicleAvailabilityQuery;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReservationServiceTest {

    private ReservationRepository repository;
    private ReservationEventPublisher publisher;
    private VehicleAvailabilityQuery availability;
    private SimpleMeterRegistry meterRegistry;
    private ReservationService service;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(ReservationRepository.class);
        publisher = Mockito.mock(ReservationEventPublisher.class);
        availability = Mockito.mock(VehicleAvailabilityQuery.class);
        meterRegistry = new SimpleMeterRegistry();
        service = new ReservationService(repository, publisher, availability, 15, meterRegistry);
        when(repository.save(any(Reservation.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private void vehicleIs(UUID vehicle, String state) {
        when(availability.find(vehicle)).thenReturn(Optional.of(new VehicleSnapshot(vehicle, "BIKE", "ZONE-1", state)));
    }

    @Test
    void createsReservationWithZoneAndTypeFromAvailabilityAndPublishesEvent() {
        UUID vehicle = UUID.randomUUID();
        vehicleIs(vehicle, "AVAILABLE");

        Reservation r = service.createReservation(UUID.randomUUID(), vehicle);

        assertEquals(ReservationStatus.PENDING, r.getStatus());
        assertEquals("ZONE-1", r.getZoneId());
        assertEquals("BIKE", r.getVehicleType());
        verify(publisher).publishReservationCreated(r);
    }

    @Test
    void rejectsSecondReservationOfSameVehicleByAnotherUser() {
        UUID vehicle = UUID.randomUUID();
        vehicleIs(vehicle, "AVAILABLE");
        when(repository.existsActiveByVehicleId(vehicle)).thenReturn(true);

        assertThrows(VehicleAlreadyReservedException.class,
                () -> service.createReservation(UUID.randomUUID(), vehicle));
        verify(repository, never()).save(any());
        verify(publisher, never()).publishReservationCreated(any());
    }

    @Test
    void rejectsVehicleThatIsNotAvailable() {
        UUID vehicle = UUID.randomUUID();
        vehicleIs(vehicle, "CHARGING");

        assertThrows(VehicleNotAvailableException.class, () -> service.createReservation(UUID.randomUUID(), vehicle));
        verify(repository, never()).save(any());
    }

    @Test
    void unknownVehicleIsNotFound() {
        UUID vehicle = UUID.randomUUID();
        when(availability.find(vehicle)).thenReturn(Optional.empty());

        assertThrows(NoSuchElementException.class, () -> service.createReservation(UUID.randomUUID(), vehicle));
    }

    @Test
    void availabilityDownFailsExplicitlyWithoutSaving() {
        UUID vehicle = UUID.randomUUID();
        when(availability.find(vehicle)).thenThrow(new DependencyUnavailableException("availability", null));

        assertThrows(DependencyUnavailableException.class,
                () -> service.createReservation(UUID.randomUUID(), vehicle));
        verify(repository, never()).save(any());
    }

    @Test
    void confirmingPublishesReservationConfirmed() {
        Reservation r = Reservation.create(UUID.randomUUID(), UUID.randomUUID(), "Z1");
        when(repository.findById(r.getId())).thenReturn(Optional.of(r));

        service.confirmReservation(r.getId(), r.getUserId());

        assertEquals(ReservationStatus.CONFIRMED, r.getStatus());
        verify(publisher).publishReservationConfirmed(r);
    }

    @Test
    void onlyOwnerCanCancel() {
        Reservation r = Reservation.create(UUID.randomUUID(), UUID.randomUUID(), "Z1");
        when(repository.findById(r.getId())).thenReturn(Optional.of(r));

        assertThrows(SecurityException.class, () -> service.cancelReservation(r.getId(), UUID.randomUUID()));
    }

    @Test
    void expiresPendingReservationsAndPublishesOneEventEach() {
        Reservation a = Reservation.create(UUID.randomUUID(), UUID.randomUUID(), "Z1");
        Reservation b = Reservation.create(UUID.randomUUID(), UUID.randomUUID(), "Z2");
        when(repository.findPendingBefore(any(Instant.class))).thenReturn(List.of(a, b));

        int expired = service.expireUnusedReservations();

        assertEquals(2, expired);
        assertEquals(ReservationStatus.EXPIRED, a.getStatus());
        verify(publisher).publishReservationExpired(a);
        verify(publisher).publishReservationExpired(b);
    }

    @Test
    void expiresConfirmedReservationWhoseRideNeverStarted() {
        Reservation confirmed = Reservation.create(UUID.randomUUID(), UUID.randomUUID(), "Z1");
        confirmed.confirm();
        when(repository.findConfirmedBefore(any(Instant.class))).thenReturn(List.of(confirmed));

        int expired = service.expireUnusedReservations();

        assertEquals(1, expired);
        assertEquals(ReservationStatus.EXPIRED, confirmed.getStatus());
        verify(publisher).publishReservationExpired(confirmed);
    }

    @Test
    void rideStartedFulfillsActiveReservationAndIgnoresInactiveOne() {
        Reservation active = Reservation.create(UUID.randomUUID(), UUID.randomUUID(), "Z1");
        Reservation expired = Reservation.create(UUID.randomUUID(), UUID.randomUUID(), "Z1");
        expired.expire();
        when(repository.findById(active.getId())).thenReturn(Optional.of(active));
        when(repository.findById(expired.getId())).thenReturn(Optional.of(expired));

        service.fulfillReservation(active.getId());
        service.fulfillReservation(expired.getId());

        assertEquals(ReservationStatus.FULFILLED, active.getStatus());
        assertEquals(ReservationStatus.EXPIRED, expired.getStatus());
    }

    @Test
    void createReservationIncrementsCreatedCounter() {
        UUID vehicle = UUID.randomUUID();
        vehicleIs(vehicle, "AVAILABLE");

        service.createReservation(UUID.randomUUID(), vehicle);

        double count = meterRegistry.counter("urbanmove_reservations_total",
                "event", "created", "vehicleType", "BIKE").count();
        assertEquals(1.0, count);
    }
}
