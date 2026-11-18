package com.urbanmove.profiles.infrastructure.adapter.out.persistence;

import com.urbanmove.profiles.domain.model.Profile;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Entidad JPA de la tabla profiles. */
@Entity
@Table(name = "profiles")
public class ProfileEntity {

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String role;

    @Column(name = "full_name", nullable = false)
    private String fullName;

    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(name = "preferred_vehicle_type", nullable = false)
    private Profile.VehiclePreference preferredVehicleType;

    @Column(name = "notifications_enabled", nullable = false)
    private boolean notificationsEnabled;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Profile.ProfileStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected ProfileEntity() { }

    static ProfileEntity from(Profile p) {
        ProfileEntity e = new ProfileEntity();
        e.userId = p.getUserId();
        e.email = p.getEmail();
        e.role = p.getRole();
        e.fullName = p.getFullName();
        e.phone = p.getPhone();
        e.preferredVehicleType = p.getPreferredVehicleType();
        e.notificationsEnabled = p.isNotificationsEnabled();
        e.status = p.getStatus();
        e.createdAt = p.getCreatedAt();
        e.updatedAt = p.getUpdatedAt();
        e.deletedAt = p.getDeletedAt();
        return e;
    }

    Profile toDomain() {
        return Profile.restore(userId, email, role, fullName, phone, preferredVehicleType, notificationsEnabled,
                status, createdAt, updatedAt, deletedAt);
    }
}
