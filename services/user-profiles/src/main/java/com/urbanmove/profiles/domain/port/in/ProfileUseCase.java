package com.urbanmove.profiles.domain.port.in;

import com.urbanmove.profiles.domain.model.Profile;

import java.util.List;
import java.util.UUID;

/** Puerto de entrada de perfiles. */
public interface ProfileUseCase {

    /** Consumidor de UserRegistered. Idempotente: si el perfil ya existe no hace nada. */
    void createFromRegistration(UUID userId, String email, String role, String fullName, String phone);

    Profile get(UUID userId);

    List<Profile> list(boolean includeDeleted);

    Profile update(UUID userId, String fullName, String phone, Profile.VehiclePreference preference,
                   Boolean notificationsEnabled);

    Profile delete(UUID userId);
}
