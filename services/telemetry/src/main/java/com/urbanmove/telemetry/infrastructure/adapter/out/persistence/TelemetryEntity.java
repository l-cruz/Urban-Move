package com.urbanmove.telemetry.infrastructure.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Entidad JPA: último estado de telemetría por recurso. */
@Entity
@Table(name = "vehicle_telemetry")
public class TelemetryEntity {

    @Id
    @Column(name = "vehicle_id")
    private UUID vehicleId;

    @Column(name = "vehicle_type", nullable = false)
    private String vehicleType;

    @Column(name = "zone_id")
    private String zoneId;

    @Column(name = "battery_level", nullable = false)
    private int batteryLevel;

    private Double latitude;

    private Double longitude;

    @Column(name = "km_total", nullable = false)
    private double kmTotal;

    @Column(name = "uses_since_review", nullable = false)
    private int usesSinceReview;

    @Column(name = "has_fault", nullable = false)
    private boolean hasFault;

    @Column(name = "low_battery_notified", nullable = false)
    private boolean lowBatteryNotified;

    @Column(name = "last_reading_at", nullable = false)
    private Instant lastReadingAt;

    protected TelemetryEntity() { }

    public TelemetryEntity(UUID vehicleId, String vehicleType, String zoneId, int batteryLevel, Double latitude,
                           Double longitude, double kmTotal, int usesSinceReview, boolean hasFault,
                           boolean lowBatteryNotified, Instant lastReadingAt) {
        this.vehicleId = vehicleId;
        this.vehicleType = vehicleType;
        this.zoneId = zoneId;
        this.batteryLevel = batteryLevel;
        this.latitude = latitude;
        this.longitude = longitude;
        this.kmTotal = kmTotal;
        this.usesSinceReview = usesSinceReview;
        this.hasFault = hasFault;
        this.lowBatteryNotified = lowBatteryNotified;
        this.lastReadingAt = lastReadingAt;
    }

    public UUID getVehicleId() { return vehicleId; }
    public String getVehicleType() { return vehicleType; }
    public String getZoneId() { return zoneId; }
    public int getBatteryLevel() { return batteryLevel; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public double getKmTotal() { return kmTotal; }
    public int getUsesSinceReview() { return usesSinceReview; }
    public boolean isHasFault() { return hasFault; }
    public boolean isLowBatteryNotified() { return lowBatteryNotified; }
    public Instant getLastReadingAt() { return lastReadingAt; }
}
