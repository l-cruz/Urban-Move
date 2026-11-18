package com.urbanmove.identity.domain.port.out;

import com.urbanmove.identity.domain.model.Credential;

import java.util.Optional;

/** Puerto de salida: persistencia de credenciales. */
public interface CredentialRepository {

    Credential save(Credential credential);

    Optional<Credential> findByEmail(String email);

    boolean existsByEmail(String email);
}
