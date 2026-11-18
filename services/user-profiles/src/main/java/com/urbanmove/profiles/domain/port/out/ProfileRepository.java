package com.urbanmove.profiles.domain.port.out;

import com.urbanmove.profiles.domain.model.Profile;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: persistencia de perfiles. */
public interface ProfileRepository {

    Profile save(Profile profile);

    Optional<Profile> findById(UUID userId);

    boolean existsById(UUID userId);

    List<Profile> findAll();
}
