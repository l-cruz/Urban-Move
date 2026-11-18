package com.urbanmove.rides.domain.model;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Agregado raíz del dominio de viajes: inicio y fin de uso de un recurso, duración, zonas y coste preliminar.
 */
public class Ride {

    private final UUID id;
    private final UUID userId;
    private final UUID vehicleId;
    private final String vehicleType;
    private final UUID reservationId;
    private final String originZoneId;
    private String destinationZoneId;
    private RideStatus status;
    private final Instant startedAt;
    private Instant finishedAt;
    private Long durationSeconds;
    private BigDecimal cost;
    private Boolean destinationValidated;

    public static Ride start(UUID userId, UUID vehicleId, String vehicleType, String originZoneId,
                             UUID reservationId) {
        return new Ride(UUID.randomUUID(), userId, vehicleId, vehicleType, reservationId, originZoneId, null,
                RideStatus.IN_PROGRESS, Instant.now(), null, null, null, null);
    }

    public static Ride restore(UUID id, UUID userId, UUID vehicleId, String vehicleType, UUID reservationId,
                               String originZoneId, String destinationZoneId, RideStatus status, Instant startedAt,
                               Instant finishedAt, Long durationSeconds, BigDecimal cost,
                               Boolean destinationValidated) {
        return new Ride(id, userId, vehicleId, vehicleType, reservationId, originZoneId, destinationZoneId, status,
                startedAt, finishedAt, durationSeconds, cost, destinationValidated);
    }

    private Ride(UUID id, UUID userId, UUID vehicleId, String vehicleType, UUID reservationId, String originZoneId,
                 String destinationZoneId, RideStatus status, Instant startedAt, Instant finishedAt,
                 Long durationSeconds, BigDecimal cost, Boolean destinationValidated) {
        this.id = id;
        this.userId = userId;
        this.vehicleId = vehicleId;
        this.vehicleType = vehicleType;
        this.reservationId = reservationId;
        this.originZoneId = originZoneId;
        this.destinationZoneId = destinationZoneId;
        this.status = status;
        this.startedAt = startedAt;
        this.finishedAt = finishedAt;
        this.durationSeconds = durationSeconds;
        this.cost = cost;
        this.destinationValidated = destinationValidated;
    }

    /**
     * Finaliza el viaje en la zona de destino y calcula duración y coste preliminar.
     *
     * @param validated false si no se pudo comprobar la zona con el catálogo (degradación funcional): el viaje
     *                  se cierra igualmente y operaciones puede revisarlo después
     */
    public void finish(String destination, boolean validated, Instant at) {
        if (status != RideStatus.IN_PROGRESS) {
            throw new IllegalStateException("El viaje no está en curso. Estado: " + status);
        }
        if (destination == null || destination.isBlank()) {
            throw new IllegalArgumentException("Hay que indicar la zona de destino");
        }
        this.destinationZoneId = destination;
        this.status = RideStatus.FINISHED;
        this.finishedAt = at;
        this.durationSeconds = Math.max(0, Duration.between(startedAt, at).getSeconds());
        this.cost = Tariff.cost(vehicleType, durationSeconds);
        this.destinationValidated = validated;
    }

    public boolean belongsTo(UUID user) {
        return userId.equals(user);
    }

    // ── Getters ──────────────────────────────────────────────────────────────
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getVehicleId() { return vehicleId; }
    public String getVehicleType() { return vehicleType; }
    public UUID getReservationId() { return reservationId; }
    public String getOriginZoneId() { return originZoneId; }
    public String getDestinationZoneId() { return destinationZoneId; }
    public RideStatus getStatus() { return status; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public Long getDurationSeconds() { return durationSeconds; }
    public BigDecimal getCost() { return cost; }
    public Boolean getDestinationValidated() { return destinationValidated; }
}
