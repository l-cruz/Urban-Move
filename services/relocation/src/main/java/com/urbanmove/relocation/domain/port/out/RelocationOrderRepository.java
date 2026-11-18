package com.urbanmove.relocation.domain.port.out;

import com.urbanmove.relocation.domain.model.RelocationOrder;
import com.urbanmove.relocation.domain.model.RelocationStatus;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: persistencia de órdenes de recolocación. */
public interface RelocationOrderRepository {

    RelocationOrder save(RelocationOrder order);

    Optional<RelocationOrder> findById(UUID id);

    Optional<RelocationOrder> findOpenByTargetZone(String targetZoneId);

    /**
     * Busca la primera orden COMPLETED hacia {@code targetZoneId} cuyo {@code completedAt}
     * sea posterior a {@code completedAfter}.
     */
    Optional<RelocationOrder> findRecentCompletedByTargetZone(String targetZoneId, Instant completedAfter);

    List<RelocationOrder> findAll();

    long countByStatus(RelocationStatus status);
}
