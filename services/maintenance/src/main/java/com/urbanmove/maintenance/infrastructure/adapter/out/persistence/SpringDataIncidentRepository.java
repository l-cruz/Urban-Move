package com.urbanmove.maintenance.infrastructure.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

interface SpringDataIncidentRepository extends JpaRepository<IncidentEntity, UUID> {

    List<IncidentEntity> findByVehicleId(UUID vehicleId);
}
