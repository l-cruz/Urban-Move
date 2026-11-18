package com.urbanmove.telemetry.infrastructure.adapter.out.persistence;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface SpringDataReadingRepository extends JpaRepository<ReadingEntity, Long> {

    List<ReadingEntity> findByVehicleIdOrderByRecordedAtDesc(UUID vehicleId, Pageable page);
}
