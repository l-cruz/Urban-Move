package com.urbanmove.maintenance.domain.model;

import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;

/**
 * Agregado raíz: orden de mantenimiento de un recurso. Valida las transiciones que son responsabilidad de
 * mantenimiento (docs/state-machine.md): WITHDRAWN → CHARGING/REPAIRING → READY_FOR_SERVICE → AVAILABLE.
 */
public class MaintenanceOrder {

    private final UUID id;
    private final UUID vehicleId;
    private String vehicleType;
    private String zoneId;
    private final OrderType type;
    private final String reason;
    private final OrderSource source;
    private OrderStatus status;
    private String assignedTo;
    private String notes;
    private final Instant createdAt;
    private Instant withdrawnAt;
    private Instant startedAt;
    private Instant readyAt;
    private Instant completedAt;

    public static MaintenanceOrder open(UUID vehicleId, String vehicleType, String zoneId, OrderType type,
                                        String reason, OrderSource source) {
        if (vehicleId == null) {
            throw new IllegalArgumentException("vehicleId es obligatorio");
        }
        return new MaintenanceOrder(UUID.randomUUID(), vehicleId, vehicleType, zoneId, type, reason, source,
                OrderStatus.OPEN, null, null, Instant.now(), null, null, null, null);
    }

    public static MaintenanceOrder restore(UUID id, UUID vehicleId, String vehicleType, String zoneId, OrderType type,
                                           String reason, OrderSource source, OrderStatus status, String assignedTo,
                                           String notes, Instant createdAt, Instant withdrawnAt, Instant startedAt,
                                           Instant readyAt, Instant completedAt) {
        return new MaintenanceOrder(id, vehicleId, vehicleType, zoneId, type, reason, source, status, assignedTo,
                notes, createdAt, withdrawnAt, startedAt, readyAt, completedAt);
    }

    private MaintenanceOrder(UUID id, UUID vehicleId, String vehicleType, String zoneId, OrderType type,
                             String reason, OrderSource source, OrderStatus status, String assignedTo, String notes,
                             Instant createdAt, Instant withdrawnAt, Instant startedAt, Instant readyAt,
                             Instant completedAt) {
        this.id = id;
        this.vehicleId = vehicleId;
        this.vehicleType = vehicleType;
        this.zoneId = zoneId;
        this.type = type;
        this.reason = reason;
        this.source = source;
        this.status = status;
        this.assignedTo = assignedTo;
        this.notes = notes;
        this.createdAt = createdAt;
        this.withdrawnAt = withdrawnAt;
        this.startedAt = startedAt;
        this.readyAt = readyAt;
        this.completedAt = completedAt;
    }

    public void assign(String staff) {
        if (!status.isOpen()) {
            throw new IllegalStateException("No se puede asignar una orden " + status);
        }
        if (staff == null || staff.isBlank()) {
            throw new IllegalArgumentException("Hay que indicar a quién se asigna");
        }
        this.assignedTo = staff;
    }

    /**
     * El personal retira el recurso de la vía pública. Recibe el tipo y la zona actuales (de availability) por si
     * la orden se creó sin ellos.
     */
    public void withdraw(String currentVehicleType, String currentZoneId) {
        require("retirar", OrderStatus.OPEN);
        status = OrderStatus.WITHDRAWN;
        withdrawnAt = Instant.now();
        if (currentVehicleType != null && !currentVehicleType.isBlank()) {
            vehicleType = currentVehicleType;
        }
        if (currentZoneId != null && !currentZoneId.isBlank()) {
            zoneId = currentZoneId;
        }
    }

    /** Empieza la recarga/reparación/revisión. Devuelve el estado operativo del recurso (CHARGING o REPAIRING). */
    public String startTask() {
        require("iniciar la tarea", OrderStatus.WITHDRAWN);
        status = OrderStatus.IN_PROGRESS;
        startedAt = Instant.now();
        return type.workingState();
    }

    public void completeTask(String taskNotes) {
        require("terminar la tarea", OrderStatus.IN_PROGRESS);
        status = OrderStatus.READY_FOR_SERVICE;
        readyAt = Instant.now();
        notes = taskNotes;
    }

    /** El recurso vuelve a la calle, opcionalmente en otra zona. */
    public void returnToService(String newZoneId) {
        require("volver a servicio", OrderStatus.READY_FOR_SERVICE);
        status = OrderStatus.COMPLETED;
        completedAt = Instant.now();
        if (newZoneId != null && !newZoneId.isBlank()) {
            zoneId = newZoneId;
        }
    }

    public void cancel() {
        require("cancelar", OrderStatus.OPEN);
        status = OrderStatus.CANCELLED;
        completedAt = Instant.now();
    }

    private void require(String action, OrderStatus... allowed) {
        if (Arrays.stream(allowed).noneMatch(s -> s == status)) {
            throw new IllegalStateException("No se puede " + action + " una orden en estado " + status);
        }
    }

    public UUID getId() { return id; }
    public UUID getVehicleId() { return vehicleId; }
    public String getVehicleType() { return vehicleType; }
    public String getZoneId() { return zoneId; }
    public OrderType getType() { return type; }
    public String getReason() { return reason; }
    public OrderSource getSource() { return source; }
    public OrderStatus getStatus() { return status; }
    public String getAssignedTo() { return assignedTo; }
    public String getNotes() { return notes; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getWithdrawnAt() { return withdrawnAt; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getReadyAt() { return readyAt; }
    public Instant getCompletedAt() { return completedAt; }
}
