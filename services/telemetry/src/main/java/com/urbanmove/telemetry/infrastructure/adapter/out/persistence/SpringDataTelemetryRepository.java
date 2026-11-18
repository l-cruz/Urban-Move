package com.urbanmove.telemetry.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface SpringDataTelemetryRepository extends JpaRepository<TelemetryEntity, UUID> { }
