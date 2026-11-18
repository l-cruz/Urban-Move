package com.urbanmove.relocation.infrastructure.adapter.out.persistence;

import com.urbanmove.relocation.domain.model.RelocationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

interface SpringDataRelocationRepository extends JpaRepository<RelocationOrderEntity, UUID> {

    Optional<RelocationOrderEntity> findFirstByTargetZoneIdAndStatusIn(String targetZoneId,
                                                                      Collection<RelocationStatus> open);

    Optional<RelocationOrderEntity> findFirstByTargetZoneIdAndStatusAndCompletedAtAfter(
            String targetZoneId, RelocationStatus status, Instant completedAfter);

    long countByStatus(RelocationStatus status);
}
