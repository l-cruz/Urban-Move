package com.urbanmove.reservations.infrastructure.adapter.out.persistence;

import com.urbanmove.reservations.domain.exception.VehicleAlreadyReservedException;
import com.urbanmove.reservations.domain.model.Reservation;
import com.urbanmove.reservations.domain.model.ReservationStatus;
import com.urbanmove.reservations.domain.port.out.ReservationRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Adaptador de salida: implementa el puerto de persistencia con Spring Data JPA. */
@Component
public class JpaReservationRepository implements ReservationRepository {

    private static final List<ReservationStatus> ACTIVE =
            List.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED);

    private final SpringDataReservationRepository jpa;

    public JpaReservationRepository(SpringDataReservationRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Reservation save(Reservation reservation) {
        // Se carga la entidad existente para conservar su @Version y no pisar cambios concurrentes.
        ReservationEntity entity = jpa.findById(reservation.getId()).orElseGet(() -> new ReservationEntity(
                reservation.getId(), reservation.getUserId(), reservation.getVehicleId(),
                reservation.getZoneId(), reservation.getVehicleType(), reservation.getCreatedAt()));
        entity.setStatus(reservation.getStatus());
        entity.setConfirmedAt(reservation.getConfirmedAt());
        entity.setCancelledAt(reservation.getCancelledAt());
        entity.setExpiredAt(reservation.getExpiredAt());
        entity.setFulfilledAt(reservation.getFulfilledAt());
        try {
            return toDomain(jpa.saveAndFlush(entity));
        } catch (DataIntegrityViolationException e) {
            // Índice único parcial uq_reservations_active_vehicle: otra petición reservó el recurso antes.
            throw new VehicleAlreadyReservedException(reservation.getVehicleId());
        }
    }

    @Override
    public boolean existsActiveByVehicleId(UUID vehicleId) {
        return jpa.existsByVehicleIdAndStatusIn(vehicleId, ACTIVE);
    }

    @Override
    public Optional<Reservation> findById(UUID id) {
        return jpa.findById(id).map(JpaReservationRepository::toDomain);
    }

    @Override
    public List<Reservation> findByUserId(UUID userId) {
        return jpa.findByUserIdOrderByCreatedAtDesc(userId).stream().map(JpaReservationRepository::toDomain).toList();
    }

    @Override
    public List<Reservation> findPendingBefore(Instant createdBefore) {
        return jpa.findByStatusAndCreatedAtBefore(ReservationStatus.PENDING, createdBefore).stream()
                .map(JpaReservationRepository::toDomain).toList();
    }

    @Override
    public List<Reservation> findConfirmedBefore(Instant confirmedBefore) {
        return jpa.findByStatusAndConfirmedAtBefore(ReservationStatus.CONFIRMED, confirmedBefore).stream()
                .map(JpaReservationRepository::toDomain).toList();
    }

    @Override
    public List<Reservation> findByVehicleIdAndStatus(UUID vehicleId, ReservationStatus status) {
        return jpa.findByVehicleIdAndStatus(vehicleId, status).stream()
                .map(JpaReservationRepository::toDomain).toList();
    }

    private static Reservation toDomain(ReservationEntity e) {
        return Reservation.restore(e.getId(), e.getUserId(), e.getVehicleId(), e.getZoneId(), e.getVehicleType(),
                e.getStatus(), e.getCreatedAt(), e.getConfirmedAt(), e.getCancelledAt(), e.getExpiredAt(),
                e.getFulfilledAt());
    }
}
