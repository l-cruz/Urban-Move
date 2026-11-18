package com.urbanmove.profiles.domain.model;

import java.time.Instant;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Perfil de un usuario: datos personales, preferencias y baja lógica. No gestiona credenciales ni sesiones
 * (eso es de identity); el identificador es el mismo userId que emite identity.
 */
public class Profile {

    private static final Pattern PHONE = Pattern.compile("^\\+?[0-9 ]{9,15}$");

    private final UUID userId;
    private final String email;
    private final String role;
    private String fullName;
    private String phone;
    private VehiclePreference preferredVehicleType;
    private boolean notificationsEnabled;
    private ProfileStatus status;
    private final Instant createdAt;
    private Instant updatedAt;
    private Instant deletedAt;

    public enum VehiclePreference { BIKE, SCOOTER, ANY }

    public enum ProfileStatus { ACTIVE, DELETED }

    /** Alta a partir del evento UserRegistered. */
    public static Profile fromRegistration(UUID userId, String email, String role, String fullName, String phone) {
        Instant now = Instant.now();
        return new Profile(userId, email, role, fullName == null || fullName.isBlank() ? email : fullName,
                validPhoneOrNull(phone), VehiclePreference.ANY, true, ProfileStatus.ACTIVE, now, now, null);
    }

    public static Profile restore(UUID userId, String email, String role, String fullName, String phone,
                                  VehiclePreference preferredVehicleType, boolean notificationsEnabled,
                                  ProfileStatus status, Instant createdAt, Instant updatedAt, Instant deletedAt) {
        return new Profile(userId, email, role, fullName, phone, preferredVehicleType, notificationsEnabled, status,
                createdAt, updatedAt, deletedAt);
    }

    private Profile(UUID userId, String email, String role, String fullName, String phone,
                    VehiclePreference preferredVehicleType, boolean notificationsEnabled, ProfileStatus status,
                    Instant createdAt, Instant updatedAt, Instant deletedAt) {
        this.userId = userId;
        this.email = email;
        this.role = role;
        this.fullName = fullName;
        this.phone = phone;
        this.preferredVehicleType = preferredVehicleType;
        this.notificationsEnabled = notificationsEnabled;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.deletedAt = deletedAt;
    }

    /** Validación básica de los datos editables. Los campos null no se modifican. */
    public void update(String newFullName, String newPhone, VehiclePreference preference, Boolean notifications) {
        requireActive();
        if (newFullName != null) {
            if (newFullName.isBlank() || newFullName.length() > 120) {
                throw new IllegalArgumentException("El nombre no puede estar vacío ni superar 120 caracteres");
            }
            fullName = newFullName.trim();
        }
        if (newPhone != null) {
            if (!newPhone.isBlank() && !PHONE.matcher(newPhone).matches()) {
                throw new IllegalArgumentException("Teléfono no válido (9 a 15 dígitos, opcionalmente con +)");
            }
            phone = newPhone.isBlank() ? null : newPhone;
        }
        if (preference != null) {
            preferredVehicleType = preference;
        }
        if (notifications != null) {
            notificationsEnabled = notifications;
        }
        updatedAt = Instant.now();
    }

    /** Baja lógica: el perfil se conserva (historial, auditoría) pero queda inactivo. */
    public void delete() {
        requireActive();
        status = ProfileStatus.DELETED;
        deletedAt = Instant.now();
        updatedAt = deletedAt;
    }

    private void requireActive() {
        if (status == ProfileStatus.DELETED) {
            throw new IllegalStateException("El perfil está dado de baja");
        }
    }

    private static String validPhoneOrNull(String phone) {
        return phone != null && PHONE.matcher(phone).matches() ? phone : null;
    }

    public UUID getUserId() { return userId; }
    public String getEmail() { return email; }
    public String getRole() { return role; }
    public String getFullName() { return fullName; }
    public String getPhone() { return phone; }
    public VehiclePreference getPreferredVehicleType() { return preferredVehicleType; }
    public boolean isNotificationsEnabled() { return notificationsEnabled; }
    public ProfileStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getDeletedAt() { return deletedAt; }
}
