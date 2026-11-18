package com.urbanmove.inventory.infrastructure.adapter.out.persistence;

import com.urbanmove.inventory.domain.model.AdminStatus;
import com.urbanmove.inventory.domain.model.VehicleType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Entidad JPA de la tabla vehicles. */
@Entity
@Table(name = "vehicles")
public class VehicleEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_type", nullable = false)
    private VehicleType type;

    @Column(nullable = false)
    private String model;

    @Column(name = "purchase_date", nullable = false)
    private LocalDate purchaseDate;

    @Column(name = "purchase_price", precision = 10, scale = 2)
    private BigDecimal purchasePrice;

    private String supplier;

    @Column(name = "home_zone_id", nullable = false)
    private String homeZoneId;

    @Enumerated(EnumType.STRING)
    @Column(name = "admin_status", nullable = false)
    private AdminStatus adminStatus;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "retired_at")
    private Instant retiredAt;

    @Column(name = "retirement_reason")
    private String retirementReason;

    protected VehicleEntity() { }

    public VehicleEntity(UUID id, VehicleType type, String model, LocalDate purchaseDate, BigDecimal purchasePrice,
                         String supplier, String homeZoneId, AdminStatus adminStatus, Instant createdAt,
                         Instant retiredAt, String retirementReason) {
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
