package com.urbanmove.rides.infrastructure.adapter.out.persistence;

import com.urbanmove.rides.domain.model.RideStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface SpringDataRideRepository extends JpaRepository<RideEntity, UUID> {

    List<RideEntity> findByUserIdOrderByStartedAtDesc(UUID userId);

    Optional<RideEntity> findFirstByUserIdAndStatus(UUID userId, RideStatus status);
}
