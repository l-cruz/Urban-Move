package com.urbanmove.reservations.domain.port.out;

import com.urbanmove.reservations.domain.model.Reservation;

/**
 * Puerto de salida — publicación de eventos de dominio al bus de mensajes.
 * Desacopla el dominio de RabbitMQ o cualquier otro broker.
 */
public interface ReservationEventPublisher {

    /** Publica el evento VehicleReserved cuando se crea una reserva. */
    void publishReservationCreated(Reservation reservation);

    /** Publica el evento ReservationConfirmed cuando el usuario confirma (historial y Data Lake). */
    void publishReservationConfirmed(Reservation reservation);

    /** Publica el evento ReservationCancelled cuando se cancela. */
    void publishReservationCancelled(Reservation reservation);

    /** Publica el evento ReservationExpired cuando expira por timeout. */
    void publishReservationExpired(Reservation reservation);
}

