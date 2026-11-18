package com.urbanmove.relocation.infrastructure.adapter.out.persistence;

import com.urbanmove.relocation.domain.model.RelocationOrder;
import com.urbanmove.relocation.domain.model.RelocationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/** Entidad JPA de la tabla relocation_orders. */
@Entity
@Table(name = "relocation_orders")
public class RelocationOrderEntity {

    @Id
    private UUID id;

    @Column(name = "source_zone_id", nullable = false)
    private String sourceZoneId;

    @Column(name = "target_zone_id", nullable = false)
    private String targetZoneId;

    @Column(name = "vehicles_to_move", nullable = false)
    private int vehiclesToMove;

    @Column(name = "vehicles_moved")
    private Integer vehiclesMoved;

    private String reason;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RelocationOrder.Origin origin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RelocationStatus status;

    @Column(name = "assigned_to")
    private String assignedTo;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "assigned_at")
    private Instant assignedAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Version
    private long version;

    protected RelocationOrderEntity() { }

    RelocationOrderEntity(UUID id) {
        this.id = id;
    }

    void copyFrom(RelocationOrder o) {
        sourceZoneId = o.getSourceZoneId();
        targetZoneId = o.getTargetZoneId();
        vehiclesToMove = o.getVehiclesToMove();
        vehiclesMoved = o.getVehiclesMoved();
        reason = o.getReason();
        origin = o.getOrigin();
        status = o.getStatus();
        assignedTo = o.getAssignedTo();
        createdAt = o.getCreatedAt();
        assignedAt = o.getAssignedAt();
        startedAt = o.getStartedAt();
        completedAt = o.getCompletedAt();
    }

    RelocationOrder toDomain() {
        return RelocationOrder.restore(id, sourceZoneId, targetZoneId, vehiclesToMove, vehiclesMoved, reason, origin,
                status, assignedTo, createdAt, assignedAt, startedAt, completedAt);
    }
}
