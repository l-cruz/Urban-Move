package com.urbanmove.reservations.infrastructure.adapter.out.persistence;

import com.urbanmove.reservations.domain.model.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

interface SpringDataReservationRepository extends JpaRepository<ReservationEntity, UUID> {

    List<ReservationEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<ReservationEntity> findByStatusAndCreatedAtBefore(ReservationStatus status, Instant createdBefore);

    List<ReservationEntity> findByStatusAndConfirmedAtBefore(ReservationStatus status, Instant confirmedBefore);

    List<ReservationEntity> findByVehicleIdAndStatus(UUID vehicleId, ReservationStatus status);

    boolean existsByVehicleIdAndStatusIn(UUID vehicleId, Collection<ReservationStatus> statuses);
}
