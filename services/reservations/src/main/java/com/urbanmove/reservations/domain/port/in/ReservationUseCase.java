package com.urbanmove.reservations.domain.port.in;

import com.urbanmove.reservations.domain.model.Reservation;

import java.util.List;
import java.util.UUID;

/**
 * Puerto de entrada (driving port) — contrato que define los casos de uso
 * del microservicio de reservas. Los adaptadores REST y de mensajería llaman a esta interfaz.
 */
public interface ReservationUseCase {

    /** Crea una nueva reserva PENDING si el recurso está disponible. La zona y el tipo los fija disponibilidad. */
    Reservation createReservation(UUID userId, UUID vehicleId);

    /** El usuario confirma que va a usar el vehículo. Pasa a CONFIRMED. */
    Reservation confirmReservation(UUID reservationId, UUID userId);

    /** El usuario cancela la reserva antes de usarla. */
    Reservation cancelReservation(UUID reservationId, UUID userId);

    /** Consulta el historial de reservas de un usuario. */
    List<Reservation> getUserReservations(UUID userId);

    /** Obtiene una reserva por su identificador. */
    Reservation getReservation(UUID reservationId);

    /**
     * Expira las reservas sin usar que superan el TTL: las PENDING desde que se crearon y las CONFIRMED desde que se
     * confirmaron. Devuelve cuántas se expiraron.
     */
    int expireUnusedReservations();

    /** El viaje con este recurso reservado ha empezado (evento RideStarted). Idempotente. */
    void fulfillReservation(UUID reservationId);
}
