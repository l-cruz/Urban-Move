package com.urbanmove.identity.domain.model;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Credencial de acceso. Identity solo guarda lo necesario para autenticar (email, hash, rol); los datos de perfil
 * (nombre, teléfono, preferencias) viven en user-profiles.
 */
public class Credential {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    public static final int MIN_PASSWORD_LENGTH = 8;

    private final UUID id;
    private final String email;
    private final String passwordHash;
    private final Role role;
    private final boolean active;
    private final Instant createdAt;
    private Instant lastLoginAt;

    public static Credential register(String email, String passwordHash, Role role) {
        return new Credential(UUID.randomUUID(), normalizeEmail(email), passwordHash, role, true, Instant.now(),
                null);
    }

    public static Credential restore(UUID id, String email, String passwordHash, Role role, boolean active,
                                     Instant createdAt, Instant lastLoginAt) {
        return new Credential(id, email, passwordHash, role, active, createdAt, lastLoginAt);
    }

    private Credential(UUID id, String email, String passwordHash, Role role, boolean active, Instant createdAt,
                       Instant lastLoginAt) {
        this.id = id;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.active = active;
        this.createdAt = createdAt;
        this.lastLoginAt = lastLoginAt;
    }

    /** Valida y normaliza el email (minúsculas, sin espacios). */
    public static String normalizeEmail(String email) {
        if (email == null || !EMAIL.matcher(email.trim()).matches()) {
            throw new IllegalArgumentException("Email no válido");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public static void validatePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("La contraseña debe tener al menos " + MIN_PASSWORD_LENGTH
                    + " caracteres");
        }
    }

    public void recordLogin() {
        lastLoginAt = Instant.now();
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
    public boolean isActive() { return active; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastLoginAt() { return lastLoginAt; }
}
