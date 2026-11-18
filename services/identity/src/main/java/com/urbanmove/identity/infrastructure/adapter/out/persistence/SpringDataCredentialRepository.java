package com.urbanmove.identity.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface SpringDataCredentialRepository extends JpaRepository<CredentialEntity, UUID> {

    Optional<CredentialEntity> findByEmail(String email);

    boolean existsByEmail(String email);
}
