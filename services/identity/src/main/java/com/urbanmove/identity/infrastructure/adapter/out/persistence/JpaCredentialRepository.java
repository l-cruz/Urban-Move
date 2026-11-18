package com.urbanmove.identity.infrastructure.adapter.out.persistence;

import com.urbanmove.identity.domain.model.Credential;
import com.urbanmove.identity.domain.port.out.CredentialRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** Adaptador de salida: credenciales con Spring Data JPA. */
@Component
public class JpaCredentialRepository implements CredentialRepository {

    private final SpringDataCredentialRepository jpa;

    public JpaCredentialRepository(SpringDataCredentialRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Credential save(Credential credential) {
        try {
            return jpa.saveAndFlush(CredentialEntity.from(credential)).toDomain();
        } catch (DataIntegrityViolationException e) {
            throw new IllegalStateException("Ya existe una cuenta con ese email");
        }
    }

    @Override
    public Optional<Credential> findByEmail(String email) {
        return jpa.findByEmail(email).map(CredentialEntity::toDomain);
    }

    @Override
    public boolean existsByEmail(String email) {
        return jpa.existsByEmail(email);
    }
}
