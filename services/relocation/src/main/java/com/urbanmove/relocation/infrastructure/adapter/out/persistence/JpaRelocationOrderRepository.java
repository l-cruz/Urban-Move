package com.urbanmove.relocation.infrastructure.adapter.out.persistence;

import com.urbanmove.relocation.domain.model.RelocationOrder;
import com.urbanmove.relocation.domain.model.RelocationStatus;
import com.urbanmove.relocation.domain.port.out.RelocationOrderRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Adaptador de salida: órdenes de recolocación con Spring Data JPA. */
@Component
public class JpaRelocationOrderRepository implements RelocationOrderRepository {

    private static final List<RelocationStatus> OPEN =
            List.of(RelocationStatus.CREATED, RelocationStatus.ASSIGNED, RelocationStatus.IN_PROGRESS);

    private final SpringDataRelocationRepository jpa;

    public JpaRelocationOrderRepository(SpringDataRelocationRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public RelocationOrder save(RelocationOrder order) {
        RelocationOrderEntity entity = jpa.findById(order.getId())
                .orElseGet(() -> new RelocationOrderEntity(order.getId()));
        entity.copyFrom(order);
        try {
            return jpa.saveAndFlush(entity).toDomain();
        } catch (DataIntegrityViolationException e) {
            // uq_relocation_open_target: ya hay otra orden abierta hacia la misma zona.
            throw new IllegalStateException("Ya hay una orden de recolocación abierta hacia "
                    + order.getTargetZoneId());
        }
    }

    @Override
    public Optional<RelocationOrder> findById(UUID id) {
        return jpa.findById(id).map(RelocationOrderEntity::toDomain);
    }

    @Override
    public Optional<RelocationOrder> findOpenByTargetZone(String targetZoneId) {
        return jpa.findFirstByTargetZoneIdAndStatusIn(targetZoneId, OPEN).map(RelocationOrderEntity::toDomain);
    }

    @Override
    public Optional<RelocationOrder> findRecentCompletedByTargetZone(String targetZoneId, Instant completedAfter) {
        return jpa.findFirstByTargetZoneIdAndStatusAndCompletedAtAfter(targetZoneId, RelocationStatus.COMPLETED,
                completedAfter).map(RelocationOrderEntity::toDomain);
    }

    @Override
    public List<RelocationOrder> findAll() {
        return jpa.findAll().stream().map(RelocationOrderEntity::toDomain).toList();
    }

    @Override
    public long countByStatus(RelocationStatus status) {
        return jpa.countByStatus(status);
    }
}
