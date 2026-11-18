package com.urbanmove.availability.infrastructure.adapter.out.persistence;

import com.urbanmove.availability.domain.model.VehicleState;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

interface SpringDataVehicleAvailabilityRepository extends JpaRepository<VehicleAvailabilityEntity, UUID> {

    List<VehicleAvailabilityEntity> findByZoneId(String zoneId);

    long countByState(VehicleState state);

    @Query("select e.zoneId, e.vehicleType, e.state, count(e) from VehicleAvailabilityEntity e "
            + "group by e.zoneId, e.vehicleType, e.state order by e.zoneId, e.vehicleType, e.state")
    List<Object[]> countGrouped();
}
