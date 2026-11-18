package com.urbanmove.maintenance.infrastructure.adapter.out.persistence;

import com.urbanmove.maintenance.domain.model.Incident;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Entidad JPA de la tabla incidents. */
@Entity
@Table(name = "incidents")
public class IncidentEntity {

    @Id
    private UUID id;

    @Column(name = "vehicle_id", nullable = false)
    private UUID vehicleId;

    @Enumerated(EnumType.STRING)
    @Column(name = "incident_type", nullable = false)
    private Incident.IncidentType type;

    private String description;

    @Column(name = "reported_by")
    private String reportedBy;

    @Column(name = "reporter_role")
    private String reporterRole;

    @Column(name = "maintenance_order_id")
    private UUID maintenanceOrderId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IncidentEntity() { }

    static IncidentEntity from(Incident i) {
        IncidentEntity e = new IncidentEntity();
        e.id = i.id();
        e.vehicleId = i.vehicleId();
        e.type = i.type();
        e.description = i.description();
        e.reportedBy = i.reportedBy();
        e.reporterRole = i.reporterRole();
        e.maintenanceOrderId = i.maintenanceOrderId();
        e.createdAt = i.createdAt();
        return e;
    }

    Incident toDomain() {
        return new Incident(id, vehicleId, type, description, reportedBy, reporterRole, maintenanceOrderId,
                createdAt);
    }

    public UUID getVehicleId() { return vehicleId; }
}
