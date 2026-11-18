package com.urbanmove.profiles.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface SpringDataProfileRepository extends JpaRepository<ProfileEntity, UUID> { }
