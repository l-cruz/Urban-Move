package com.urbanmove.relocation.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Agregado raíz: orden para mover recursos desde una zona con exceso a otra con déficit.
 * Las crea el sistema a partir del data mart de demanda (Lambda relocation-proposer) o el personal a mano.
 */
public class RelocationOrder {

    private final UUID id;
    private final String sourceZoneId;
    private final String targetZoneId;
    private final int vehiclesToMove;
    private Integer vehiclesMoved;
    private final String reason;
    private final Origin origin;
    private RelocationStatus status;
    private String assignedTo;
    private final Instant createdAt;
    private Instant assignedAt;
    private Instant startedAt;
    private Instant completedAt;

    public enum Origin { SYSTEM, STAFF }

    public static RelocationOrder create(String sourceZoneId, String targetZoneId, int vehiclesToMove, String reason,
                                         Origin origin) {
        if (sourceZoneId == null || targetZoneId == null || sourceZoneId.isBlank() || targetZoneId.isBlank()) {
            throw new IllegalArgumentException("Hay que indicar zona de origen y de destino");
        }
        if (sourceZoneId.equals(targetZoneId)) {
            throw new IllegalArgumentException("La zona de origen y la de destino no pueden ser la misma");
        }
        if (vehiclesToMove < 1) {
            throw new IllegalArgumentException("Hay que mover al menos un recurso");
        }
        return new RelocationOrder(UUID.randomUUID(), sourceZoneId, targetZoneId, vehiclesToMove, null, reason, origin,
                RelocationStatus.CREATED, null, Instant.now(), null, null, null);
    }

    public static RelocationOrder restore(UUID id, String sourceZoneId, String targetZoneId, int vehiclesToMove,
                                          Integer vehiclesMoved, String reason, Origin origin, RelocationStatus status,
                                          String assignedTo, Instant createdAt, Instant assignedAt, Instant startedAt,
                                          Instant completedAt) {
        return new RelocationOrder(id, sourceZoneId, targetZoneId, vehiclesToMove, vehiclesMoved, reason, origin,
                status, assignedTo, createdAt, assignedAt, startedAt, completedAt);
    }

    private RelocationOrder(UUID id, String sourceZoneId, String targetZoneId, int vehiclesToMove,
                            Integer vehiclesMoved, String reason, Origin origin, RelocationStatus status,
                            String assignedTo, Instant createdAt, Instant assignedAt, Instant startedAt,
                            Instant completedAt) {
        this.id = id;
        this.sourceZoneId = sourceZoneId;
        this.targetZoneId = targetZoneId;
        this.vehiclesToMove = vehiclesToMove;
        this.vehiclesMoved = vehiclesMoved;
        this.reason = reason;
        this.origin = origin;
        this.status = status;
        this.assignedTo = assignedTo;
        this.createdAt = createdAt;
        this.assignedAt = assignedAt;
        this.startedAt = startedAt;
        this.completedAt = completedAt;
    }

    /** Marcar como asignada (también sirve para reasignar mientras no haya empezado). */
    public void assign(String staff) {
        if (staff == null || staff.isBlank()) {
            throw new IllegalArgumentException("Hay que indicar a quién se asigna");
        }
        require("asignar", RelocationStatus.CREATED, RelocationStatus.ASSIGNED);
        status = RelocationStatus.ASSIGNED;
        assignedTo = staff;
        assignedAt = Instant.now();
    }

    /** Marcar como en curso. */
    public void start() {
        require("iniciar", RelocationStatus.ASSIGNED);
        status = RelocationStatus.IN_PROGRESS;
        startedAt = Instant.now();
    }

    /** Marcar como completada indicando qué recursos se han movido (pueden ser menos de los pedidos). */
    public void complete(List<UUID> movedVehicleIds) {
        require("completar", RelocationStatus.IN_PROGRESS);
        status = RelocationStatus.COMPLETED;
        completedAt = Instant.now();
        vehiclesMoved = movedVehicleIds == null ? 0 : movedVehicleIds.size();
    }

    public void cancel() {
        require("cancelar", RelocationStatus.CREATED, RelocationStatus.ASSIGNED);
        status = RelocationStatus.CANCELLED;
        completedAt = Instant.now();
    }

    /** Retraso entre la creación y la finalización (lo pide el data mart de operaciones). */
    public Long delaySeconds() {
        return completedAt == null ? null : Duration.between(createdAt, completedAt).getSeconds();
    }

    private void require(String action, RelocationStatus... allowed) {
        if (Arrays.stream(allowed).noneMatch(s -> s == status)) {
            throw new IllegalStateException("No se puede " + action + " una orden en estado " + status);
        }
    }

    public UUID getId() { return id; }
    public String getSourceZoneId() { return sourceZoneId; }
    public String getTargetZoneId() { return targetZoneId; }
    public int getVehiclesToMove() { return vehiclesToMove; }
    public Integer getVehiclesMoved() { return vehiclesMoved; }
    public String getReason() { return reason; }
    public Origin getOrigin() { return origin; }
    public RelocationStatus getStatus() { return status; }
    public String getAssignedTo() { return assignedTo; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getAssignedAt() { return assignedAt; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
}
