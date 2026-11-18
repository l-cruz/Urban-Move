package com.urbanmove.relocation.application.usecase;

import com.urbanmove.relocation.domain.model.RelocationOrder;
import com.urbanmove.relocation.domain.model.RelocationStatus;
import com.urbanmove.relocation.domain.port.in.RelocationUseCase;
import com.urbanmove.relocation.domain.port.out.RelocationEventPublisher;
import com.urbanmove.relocation.domain.port.out.RelocationOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;

/** Casos de uso de recolocación. */
@Service
@Transactional
public class RelocationService implements RelocationUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(RelocationService.class);

    private final RelocationOrderRepository repository;
    private final RelocationEventPublisher events;
    private final int defaultVehiclesToMove;
    private final int cooldownMinutes;

    public RelocationService(RelocationOrderRepository repository, RelocationEventPublisher events,
                             @Value("${urbanmove.relocation.default-vehicles-to-move:3}") int defaultVehiclesToMove,
                             @Value("${urbanmove.relocation.cooldown-minutes:30}") int cooldownMinutes) {
        this.repository = repository;
        this.events = events;
        this.defaultVehiclesToMove = defaultVehiclesToMove;
        this.cooldownMinutes = cooldownMinutes;
    }

    @Override
    public ProposalResult propose(String targetZoneId, String sourceZoneId, String reason) {
        var existing = repository.findOpenByTargetZone(targetZoneId);
        if (existing.isPresent()) {
            LOG.info("Ya hay una orden abierta hacia {} ({}): no se duplica", targetZoneId, existing.get().getId());
            return new ProposalResult(existing.get(), false);
        }
        Instant cooldownThreshold = Instant.now().minusSeconds((long) cooldownMinutes * 60);
        var recent = repository.findRecentCompletedByTargetZone(targetZoneId, cooldownThreshold);
        if (recent.isPresent()) {
            LOG.info("Orden completada recientemente hacia {} ({}): periodo de espera de {} min activo",
                    targetZoneId, recent.get().getId(), cooldownMinutes);
            return new ProposalResult(recent.get(), false);
        }
        events.hotspotDetected(targetZoneId, sourceZoneId, reason);
        RelocationOrder saved = repository.save(RelocationOrder.create(sourceZoneId, targetZoneId,
                defaultVehiclesToMove, reason, RelocationOrder.Origin.SYSTEM));
        events.orderCreated(saved);
        return new ProposalResult(saved, true);
    }

    @Override
    public RelocationOrder create(String sourceZoneId, String targetZoneId, Integer vehiclesToMove, String reason) {
        RelocationOrder saved = repository.save(RelocationOrder.create(sourceZoneId, targetZoneId,
                vehiclesToMove == null ? defaultVehiclesToMove : vehiclesToMove, reason, RelocationOrder.Origin.STAFF));
        events.orderCreated(saved);
        return saved;
    }

    @Override
    public RelocationOrder assign(UUID orderId, String staff) {
        RelocationOrder order = get(orderId);
        order.assign(staff);
        RelocationOrder saved = repository.save(order);
        events.statusChanged(saved);
        return saved;
    }

    @Override
    public RelocationOrder start(UUID orderId) {
        RelocationOrder order = get(orderId);
        order.start();
        RelocationOrder saved = repository.save(order);
        events.statusChanged(saved);
        return saved;
    }

    @Override
    public RelocationOrder complete(UUID orderId, List<UUID> movedVehicleIds) {
        RelocationOrder order = get(orderId);
        List<UUID> moved = movedVehicleIds == null ? List.of() : movedVehicleIds;
        order.complete(moved);
        RelocationOrder saved = repository.save(order);
        events.orderCompleted(saved, moved);
        return saved;
    }

    @Override
    public RelocationOrder cancel(UUID orderId) {
        RelocationOrder order = get(orderId);
        order.cancel();
        RelocationOrder saved = repository.save(order);
        events.statusChanged(saved);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public RelocationOrder get(UUID orderId) {
        return repository.findById(orderId)
                .orElseThrow(() -> new NoSuchElementException("Orden de recolocación no encontrada: " + orderId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RelocationOrder> list(RelocationStatus status) {
        return repository.findAll().stream()
                .filter(o -> status == null || o.getStatus() == status)
                .sorted(Comparator.comparing(RelocationOrder::getCreatedAt).reversed())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<RelocationStatus, Long> stats() {
        Map<RelocationStatus, Long> stats = new EnumMap<>(RelocationStatus.class);
        for (RelocationStatus s : RelocationStatus.values()) {
            stats.put(s, repository.countByStatus(s));
        }
        return stats;
    }
}
