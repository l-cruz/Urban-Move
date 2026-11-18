package com.urbanmove.telemetry.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Entidad JPA: histórico de lecturas (append-only). */
@Entity
@Table(name = "telemetry_readings")
public class ReadingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Column(name = "battery_level", nullable = false)
    private int batteryLevel;

    private Double latitude;

    private Double longitude;

    @Column(name = "zone_id")
    private String zoneId;

    @Column(name = "km_delta")
    private Double kmDelta;

    @Column(name = "has_fault")
    private Boolean hasFault;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected ReadingEntity() { }

    public ReadingEntity(UUID vehicleId, int batteryLevel, Double latitude, Double longitude, String zoneId,
                         Double kmDelta, Boolean hasFault, Instant recordedAt) {
        this.vehicleId = vehicleId;
        this.batteryLevel = batteryLevel;
        this.latitude = latitude;
        this.longitude = longitude;
        this.zoneId = zoneId;
        this.kmDelta = kmDelta;
        this.hasFault = hasFault;
        this.recordedAt = recordedAt;
    }

    public UUID getVehicleId() { return vehicleId; }
    public int getBatteryLevel() { return batteryLevel; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public String getZoneId() { return zoneId; }
    public Double getKmDelta() { return kmDelta; }
    public Boolean getHasFault() { return hasFault; }
    public Instant getRecordedAt() { return recordedAt; }
}
