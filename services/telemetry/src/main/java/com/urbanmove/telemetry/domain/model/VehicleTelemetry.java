package com.urbanmove.telemetry.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Último estado de telemetría de un recurso: batería, ubicación, kilómetros, usos desde la última revisión y avería.
 */
public class VehicleTelemetry {

    private final UUID vehicleId;
    private final String vehicleType;
    private String zoneId;
    private int batteryLevel;
    private Double latitude;
    private Double longitude;
    private double kmTotal;
    private int usesSinceReview;
    private boolean hasFault;
    /** Evita publicar VehicleBatteryLow en cada lectura mientras la batería siga baja. */
    private boolean lowBatteryNotified;
    private Instant lastReadingAt;

    public static VehicleTelemetry register(UUID vehicleId, String vehicleType, String zoneId) {
        return new VehicleTelemetry(vehicleId, vehicleType, zoneId, 100, null, null, 0, 0, false, false,
                Instant.now());
    }

    public static VehicleTelemetry restore(UUID vehicleId, String vehicleType, String zoneId, int batteryLevel,
                                           Double latitude, Double longitude, double kmTotal, int usesSinceReview,
                                           boolean hasFault, boolean lowBatteryNotified, Instant lastReadingAt) {
        return new VehicleTelemetry(vehicleId, vehicleType, zoneId, batteryLevel, latitude, longitude, kmTotal,
                usesSinceReview, hasFault, lowBatteryNotified, lastReadingAt);
    }

    private VehicleTelemetry(UUID vehicleId, String vehicleType, String zoneId, int batteryLevel, Double latitude,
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

    /**
     * Aplica una lectura y devuelve qué ha cambiado. {@code batteryBecameLow} y {@code faultDetected} solo son true
     * en la lectura que cruza el umbral: así no se inunda el bus con el mismo aviso.
     */
    public ReadingOutcome applyReading(Reading reading, TelemetryRules rules) {
        reading.validate();
        this.batteryLevel = reading.batteryLevel();
        if (reading.latitude() != null && reading.longitude() != null) {
            this.latitude = reading.latitude();
            this.longitude = reading.longitude();
        }
        if (reading.zoneId() != null && !reading.zoneId().isBlank()) {
            this.zoneId = reading.zoneId();
        }
        if (reading.kmDelta() != null) {
            this.kmTotal += reading.kmDelta();
        }
        boolean faultDetected = Boolean.TRUE.equals(reading.hasFault()) && !hasFault;
        if (reading.hasFault() != null) {
            this.hasFault = reading.hasFault();
        }

        boolean batteryBecameLow = false;
        if (batteryLevel < rules.lowBatteryThreshold()) {
            batteryBecameLow = !lowBatteryNotified;
            lowBatteryNotified = true;
        } else {
            lowBatteryNotified = false;
        }
        this.lastReadingAt = Instant.now();
        return new ReadingOutcome(batteryBecameLow, faultDetected, needsMaintenance(rules));
    }

    /** RideFinished: un uso más desde la última revisión; el recurso queda en la zona de destino. */
    public void rideFinished(String destinationZoneId) {
        usesSinceReview++;
        if (destinationZoneId != null && !destinationZoneId.isBlank()) {
            zoneId = destinationZoneId;
        }
    }

    /** VehicleReturnedToService: según la tarea hecha se recarga la batería o se reinicia el contador de usos. */
    public void returnedToService(String orderType) {
        hasFault = false;
        lowBatteryNotified = false;
        if ("RECHARGE".equals(orderType)) {
            batteryLevel = 100;
        } else {
            usesSinceReview = 0;
        }
    }

    /** Batería baja, avería o demasiados usos desde la última revisión (misma regla que la Lambda). */
    public boolean needsMaintenance(TelemetryRules rules) {
        return batteryLevel < rules.lowBatteryThreshold() || hasFault || usesSinceReview >= rules.maxUsesSinceReview();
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

    public record ReadingOutcome(boolean batteryBecameLow, boolean faultDetected, boolean needsMaintenance) { }
}
