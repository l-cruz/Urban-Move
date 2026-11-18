package com.urbanmove.rides.infrastructure.adapter.out.persistence;

import com.urbanmove.rides.domain.model.RideStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Entidad JPA de la tabla rides. */
@Entity
@Table(name = "rides")
public class RideEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "vehicle_type", nullable = false)
    private String vehicleType;

    @Column(name = "reservation_id")
    private UUID reservationId;

    @Column(name = "origin_zone_id", nullable = false)
    private String originZoneId;

    @Column(name = "destination_zone_id")
    private String destinationZoneId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RideStatus status;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "duration_seconds")
    private Long durationSeconds;

    @Column(precision = 10, scale = 2)
    private BigDecimal cost;

    @Column(name = "destination_validated")
    private Boolean destinationValidated;

    @Version
    private long version;

    protected RideEntity() { }

    public RideEntity(UUID id, UUID userId, UUID vehicleId, String vehicleType, UUID reservationId,
                      String originZoneId, Instant startedAt) {
        this.id = id;
        this.userId = userId;
        this.vehicleId = vehicleId;
        this.vehicleType = vehicleType;
        this.reservationId = reservationId;
        this.originZoneId = originZoneId;
        this.startedAt = startedAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getVehicleId() { return vehicleId; }
    public String getVehicleType() { return vehicleType; }
    public UUID getReservationId() { return reservationId; }
    public String getOriginZoneId() { return originZoneId; }
    public String getDestinationZoneId() { return destinationZoneId; }
    public void setDestinationZoneId(String destinationZoneId) { this.destinationZoneId = destinationZoneId; }
    public RideStatus getStatus() { return status; }
    public void setStatus(RideStatus status) { this.status = status; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
    public void setFinishedAt(Instant finishedAt) { this.finishedAt = finishedAt; }
    public Long getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(Long durationSeconds) { this.durationSeconds = durationSeconds; }
    public BigDecimal getCost() { return cost; }
    public void setCost(BigDecimal cost) { this.cost = cost; }
    public Boolean getDestinationValidated() { return destinationValidated; }
    public void setDestinationValidated(Boolean destinationValidated) {
        this.destinationValidated = destinationValidated;
    }
}
