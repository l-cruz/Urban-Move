package com.urbanmove.availability.infrastructure.adapter.out.persistence;

import com.urbanmove.availability.domain.model.VehicleState;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/** Entidad JPA de la tabla vehicle_availability. */
@Entity
@Table(name = "vehicle_availability")
public class VehicleAvailabilityEntity {

    @Id
    @Column(name = "vehicle_id")
    private UUID vehicleId;

    @Column(name = "vehicle_type", nullable = false)
    private String vehicleType;

    @Column(name = "zone_id", nullable = false)
    private String zoneId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VehicleState state;

    @Column(name = "reserved_by")
    private UUID reservedBy;

    @Column(name = "reservation_id")
    private UUID reservationId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Bloqueo optimista: dos eventos simultáneos sobre el mismo recurso no se pisan. */
    @Version
    private long version;

    protected VehicleAvailabilityEntity() { }

    public VehicleAvailabilityEntity(UUID vehicleId, String vehicleType) {
        this.vehicleId = vehicleId;
        this.vehicleType = vehicleType;
    }

    public UUID getVehicleId() { return vehicleId; }
    public String getVehicleType() { return vehicleType; }
    public String getZoneId() { return zoneId; }
    public void setZoneId(String zoneId) { this.zoneId = zoneId; }
    public VehicleState getState() { return state; }
    public void setState(VehicleState state) { this.state = state; }
    public UUID getReservedBy() { return reservedBy; }
    public void setReservedBy(UUID reservedBy) { this.reservedBy = reservedBy; }
    public UUID getReservationId() { return reservationId; }
    public void setReservationId(UUID reservationId) { this.reservationId = reservationId; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
