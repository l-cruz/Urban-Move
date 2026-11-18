package com.urbanmove.profiles.application.usecase;

import com.urbanmove.profiles.domain.model.Profile;
import com.urbanmove.profiles.domain.port.in.ProfileUseCase;
import com.urbanmove.profiles.domain.port.out.ProfileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

/** Casos de uso de perfiles. */
@Service
@Transactional
public class ProfileService implements ProfileUseCase {

    private final ProfileRepository repository;

    public ProfileService(ProfileRepository repository) {
        this.repository = repository;
    }

    @Override
    public void createFromRegistration(UUID userId, String email, String role, String fullName, String phone) {
        if (!repository.existsById(userId)) {
            repository.save(Profile.fromRegistration(userId, email, role, fullName, phone));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Profile get(UUID userId) {
        return repository.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("Perfil no encontrado: " + userId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Profile> list(boolean includeDeleted) {
        return repository.findAll().stream()
                .filter(p -> includeDeleted || p.getStatus() == Profile.ProfileStatus.ACTIVE)
                .sorted(Comparator.comparing(Profile::getCreatedAt).reversed())
                .toList();
    }

    @Override
    public Profile update(UUID userId, String fullName, String phone, Profile.VehiclePreference preference,
                          Boolean notificationsEnabled) {
        Profile profile = get(userId);
        profile.update(fullName, phone, preference, notificationsEnabled);
        return repository.save(profile);
    }

    @Override
    public Profile delete(UUID userId) {
        Profile profile = get(userId);
        profile.delete();
        return repository.save(profile);
    }
}
