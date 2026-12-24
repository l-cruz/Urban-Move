package com.urbanmove.reservations.domain.port.out;

import com.urbanmove.reservations.domain.model.Reservation;
import com.urbanmove.reservations.domain.model.ReservationStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de salida (driven port) — contrato de persistencia.
 * El adaptador JPA implementa esta interfaz; el dominio no conoce JPA.
 */
public interface ReservationRepository {

    /**
     * Guarda la reserva. Lanza VehicleAlreadyReservedException si la base de datos rechaza una segunda reserva
     * activa del mismo recurso (carrera entre dos peticiones simultáneas).
     */
    Reservation save(Reservation reservation);

    /** true si el recurso tiene una reserva PENDING o CONFIRMED de cualquier usuario. */
    boolean existsActiveByVehicleId(UUID vehicleId);

    Optional<Reservation> findById(UUID id);

    List<Reservation> findByUserId(UUID userId);

    /** Busca reservas PENDING creadas antes del instante dado (para expiración). */
    List<Reservation> findPendingBefore(Instant createdBefore);

    /** Busca reservas CONFIRMED confirmadas antes del instante dado y cuyo viaje no ha empezado (para expiración). */
    List<Reservation> findConfirmedBefore(Instant confirmedBefore);

    List<Reservation> findByVehicleIdAndStatus(UUID vehicleId, ReservationStatus status);
}

