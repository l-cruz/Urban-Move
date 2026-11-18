package com.urbanmove.inventory.domain.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Activo de la flota (vista administrativa): identificador, tipo, modelo, compra y estado administrativo.
 * El estado operativo (disponible, en uso, cargando...) NO vive aquí sino en availability.
 */
public class Vehicle {

    private final UUID id;
    private final VehicleType type;
    private final String model;
    private final LocalDate purchaseDate;
    private final BigDecimal purchasePrice;
    private final String supplier;
    private final String homeZoneId;
    private AdminStatus adminStatus;
    private final Instant createdAt;
    private Instant retiredAt;
    private String retirementReason;

    /** Alta por compra o incorporación (adquisiciones fusionado en inventario, ver docs/data-ownership.md). */
    public static Vehicle acquire(VehicleType type, String model, LocalDate purchaseDate, BigDecimal purchasePrice,
                                  String supplier, String homeZoneId) {
        if (type == null) {
            throw new IllegalArgumentException("El tipo de recurso es obligatorio (BIKE o SCOOTER)");
        }
        if (model == null || model.isBlank()) {
            throw new IllegalArgumentException("El modelo es obligatorio");
        }
        if (homeZoneId == null || homeZoneId.isBlank()) {
            throw new IllegalArgumentException("Hay que indicar la zona donde se pone en servicio");
        }
        if (purchasePrice != null && purchasePrice.signum() < 0) {
            throw new IllegalArgumentException("El precio de compra no puede ser negativo");
        }
        return new Vehicle(UUID.randomUUID(), type, model, purchaseDate == null ? LocalDate.now() : purchaseDate,
                purchasePrice, supplier, homeZoneId, AdminStatus.ACTIVE, Instant.now(), null, null);
    }

    public static Vehicle restore(UUID id, VehicleType type, String model, LocalDate purchaseDate,
                                  BigDecimal purchasePrice, String supplier, String homeZoneId, AdminStatus status,
                                  Instant createdAt, Instant retiredAt, String retirementReason) {
        return new Vehicle(id, type, model, purchaseDate, purchasePrice, supplier, homeZoneId, status, createdAt,
                retiredAt, retirementReason);
    }

    private Vehicle(UUID id, VehicleType type, String model, LocalDate purchaseDate, BigDecimal purchasePrice,
                    String supplier, String homeZoneId, AdminStatus adminStatus, Instant createdAt, Instant retiredAt,
                    String retirementReason) {
        this.id = id;
        this.type = type;
        this.model = model;
        this.purchaseDate = purchaseDate;
        this.purchasePrice = purchasePrice;
        this.supplier = supplier;
        this.homeZoneId = homeZoneId;
        this.adminStatus = adminStatus;
        this.createdAt = createdAt;
        this.retiredAt = retiredAt;
        this.retirementReason = retirementReason;
    }

    /** Baja definitiva (estado RETIRED del ciclo de vida). */
    public void retire(String reason) {
        if (adminStatus == AdminStatus.RETIRED) {
            throw new IllegalStateException("El recurso " + id + " ya está dado de baja");
        }
        this.adminStatus = AdminStatus.RETIRED;
        this.retiredAt = Instant.now();
        this.retirementReason = reason;
    }

    public UUID getId() { return id; }
    public VehicleType getType() { return type; }
    public String getModel() { return model; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public String getSupplier() { return supplier; }
    public String getHomeZoneId() { return homeZoneId; }
    public AdminStatus getAdminStatus() { return adminStatus; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getRetiredAt() { return retiredAt; }
    public String getRetirementReason() { return retirementReason; }
}
