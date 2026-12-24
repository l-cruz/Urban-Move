package com.urbanmove.reservations.domain;

import com.urbanmove.reservations.domain.model.Reservation;
import com.urbanmove.reservations.domain.model.ReservationStatus;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReservationTest {

    private Reservation newReservation() {
        return Reservation.create(UUID.randomUUID(), UUID.randomUUID(), "ZONE-1");
    }

    @Test
    void newReservationIsPending() {
        assertEquals(ReservationStatus.PENDING, newReservation().getStatus());
    }

    @Test
    void confirmFromPendingWorks() {
        Reservation r = newReservation();
        r.confirm();
        assertEquals(ReservationStatus.CONFIRMED, r.getStatus());
        assertNotNull(r.getConfirmedAt());
    }

    @Test
    void cannotConfirmTwice() {
        Reservation r = newReservation();
        r.confirm();
        assertThrows(IllegalStateException.class, r::confirm);
    }

    @Test
    void confirmedReservationCanExpire() {
        Reservation r = newReservation();
        r.confirm();
        r.expire();
        assertEquals(ReservationStatus.EXPIRED, r.getStatus());
        assertNotNull(r.getExpiredAt());
    }

    @Test
    void cannotExpireAReservationAlreadyUsedInARide() {
        Reservation r = newReservation();
        r.confirm();
        r.fulfill();
        assertThrows(IllegalStateException.class, r::expire);
    }

    @Test
    void fulfilledReservationIsNoLongerActive() {
        Reservation r = newReservation();
        r.confirm();
        r.fulfill();
        assertEquals(ReservationStatus.FULFILLED, r.getStatus());
        assertThrows(IllegalStateException.class, r::cancel);
    }

    @Test
    void cannotCancelAnExpiredReservation() {
        Reservation r = newReservation();
        r.expire();
        assertThrows(IllegalStateException.class, r::cancel);
    }
}
