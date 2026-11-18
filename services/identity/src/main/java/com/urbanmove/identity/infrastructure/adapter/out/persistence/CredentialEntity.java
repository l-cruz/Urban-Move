package com.urbanmove.identity.infrastructure.adapter.out.persistence;

import com.urbanmove.identity.domain.model.Credential;
import com.urbanmove.identity.domain.model.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Entidad JPA de la tabla credentials. */
@Entity
@Table(name = "credentials")
public class CredentialEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_login_at")
    private Instant lastLoginAt;

    protected CredentialEntity() { }

    static CredentialEntity from(Credential c) {
        CredentialEntity e = new CredentialEntity();
        e.id = c.getId();
        e.email = c.getEmail();
        e.passwordHash = c.getPasswordHash();
        e.role = c.getRole();
        e.active = c.isActive();
        e.createdAt = c.getCreatedAt();
        e.lastLoginAt = c.getLastLoginAt();
        return e;
    }

    Credential toDomain() {
        return Credential.restore(id, email, passwordHash, role, active, createdAt, lastLoginAt);
    }
}
