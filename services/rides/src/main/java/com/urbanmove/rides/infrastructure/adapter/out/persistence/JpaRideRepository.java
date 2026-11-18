package com.urbanmove.rides.infrastructure.adapter.out.persistence;

import com.urbanmove.rides.domain.model.Ride;
import com.urbanmove.rides.domain.model.RideStatus;
import com.urbanmove.rides.domain.port.out.RideRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Adaptador de salida: persistencia de viajes con Spring Data JPA. */
@Component
public class JpaRideRepository implements RideRepository {

    private final SpringDataRideRepository jpa;

    public JpaRideRepository(SpringDataRideRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Ride save(Ride ride) {
        RideEntity entity = jpa.findById(ride.getId()).orElseGet(() -> new RideEntity(ride.getId(), ride.getUserId(),
                ride.getVehicleId(), ride.getVehicleType(), ride.getReservationId(), ride.getOriginZoneId(),
                ride.getStartedAt()));
        entity.setStatus(ride.getStatus());
        entity.setDestinationZoneId(ride.getDestinationZoneId());
        entity.setFinishedAt(ride.getFinishedAt());
        entity.setDurationSeconds(ride.getDurationSeconds());
        entity.setCost(ride.getCost());
        entity.setDestinationValidated(ride.getDestinationValidated());
        try {
            return toDomain(jpa.saveAndFlush(entity));
        } catch (DataIntegrityViolationException e) {
            // uq_rides_active_user / uq_rides_active_vehicle: otra petición simultánea ganó la carrera.
            throw new IllegalStateException("Ya hay un viaje en curso para este usuario o este vehículo");
        }
    }

    @Override
    public Optional<Ride> findById(UUID id) {
        return jpa.findById(id).map(JpaRideRepository::toDomain);
    }

    @Override
    public List<Ride> findByUserId(UUID userId) {
        return jpa.findByUserIdOrderByStartedAtDesc(userId).stream().map(JpaRideRepository::toDomain).toList();
    }

    @Override
    public Optional<Ride> findInProgressByUserId(UUID userId) {
        return jpa.findFirstByUserIdAndStatus(userId, RideStatus.IN_PROGRESS).map(JpaRideRepository::toDomain);
    }

    private static Ride toDomain(RideEntity e) {
        return Ride.restore(e.getId(), e.getUserId(), e.getVehicleId(), e.getVehicleType(), e.getReservationId(),
                e.getOriginZoneId(), e.getDestinationZoneId(), e.getStatus(), e.getStartedAt(), e.getFinishedAt(),
                e.getDurationSeconds(), e.getCost(), e.getDestinationValidated());
    }
}
