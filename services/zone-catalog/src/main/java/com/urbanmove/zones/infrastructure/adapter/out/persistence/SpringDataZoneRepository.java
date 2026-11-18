package com.urbanmove.zones.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

interface SpringDataZoneRepository extends JpaRepository<ZoneEntity, String> { }
