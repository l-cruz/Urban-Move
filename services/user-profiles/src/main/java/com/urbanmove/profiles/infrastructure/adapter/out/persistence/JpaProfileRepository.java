package com.urbanmove.profiles.infrastructure.adapter.out.persistence;

import com.urbanmove.profiles.domain.model.Profile;
import com.urbanmove.profiles.domain.port.out.ProfileRepository;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Adaptador de salida: perfiles con Spring Data JPA. */
@Component
public class JpaProfileRepository implements ProfileRepository {

    private final SpringDataProfileRepository jpa;

    public JpaProfileRepository(SpringDataProfileRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Profile save(Profile profile) {
        return jpa.save(ProfileEntity.from(profile)).toDomain();
    }

    @Override
    public Optional<Profile> findById(UUID userId) {
        return jpa.findById(userId).map(ProfileEntity::toDomain);
    }

    @Override
    public boolean existsById(UUID userId) {
        return jpa.existsById(userId);
    }

    @Override
    public List<Profile> findAll() {
        return jpa.findAll().stream().map(ProfileEntity::toDomain).toList();
    }
}
