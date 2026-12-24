package com.urbanmove.reservations.domain.model;

/** Estados posibles del ciclo de vida de una reserva. */
public enum ReservationStatus {
    /** Creada, esperando confirmación del usuario. */
    PENDING,
    /** Confirmada: el usuario va a usar el recurso. */
    CONFIRMED,
    /** El viaje con el recurso reservado ha empezado (RideStarted). Estado final. */
    FULFILLED,
    /** Cancelada voluntariamente por el usuario. */
    CANCELLED,
    /** Expirada automáticamente por timeout: sin confirmar, o confirmada sin iniciar el viaje. */
    EXPIRED
}
