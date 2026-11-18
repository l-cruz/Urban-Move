package com.urbanmove.rides.application.usecase;

import com.urbanmove.common.error.DependencyUnavailableException;
import com.urbanmove.rides.domain.model.ParkingCheck;
import com.urbanmove.rides.domain.model.Ride;
import com.urbanmove.rides.domain.model.VehicleSnapshot;
import com.urbanmove.rides.domain.port.in.RideUseCase;
import com.urbanmove.rides.domain.port.out.RideEventPublisher;
import com.urbanmove.rides.domain.port.out.RideRepository;
import com.urbanmove.rides.domain.port.out.VehicleAvailabilityQuery;
import com.urbanmove.rides.domain.port.out.ZoneCatalogQuery;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.UUID;

/**
 * Casos de uso de viajes.
 *
 * <ul>
 *   <li><b>Inicio</b>: necesita saber el estado real del recurso (availability). Si availability no responde se
 *       devuelve 503: empezar un viaje con un recurso en mantenimiento sería peor que reintentar.</li>
 *   <li><b>Fin</b>: el catálogo de zonas comprueba que se puede aparcar en la zona de destino. Si el catálogo
 *       no responde se aplica <b>degradación funcional</b>: el viaje se cierra igualmente (el usuario no puede
 *       quedarse "atrapado" en un viaje) con {@code destinationValidated=false}, se registra un aviso con el
 *       correlationId y se incrementa {@code urbanmove_degraded_operations_total}.</li>
 * </ul>
 */
@Service
@Transactional
public class RideService implements RideUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(RideService.class);

    private final RideRepository repository;
    private final RideEventPublisher events;
    private final VehicleAvailabilityQuery availability;
    private final ZoneCatalogQuery zones;
    private final MeterRegistry metrics;

    public RideService(RideRepository repository, RideEventPublisher events, VehicleAvailabilityQuery availability,
                       ZoneCatalogQuery zones, MeterRegistry metrics) {
        this.repository = repository;
        this.events = events;
        this.availability = availability;
        this.zones = zones;
        this.metrics = metrics;
    }

    @Override
    public Ride startRide(UUID userId, UUID vehicleId) {
        if (repository.findInProgressByUserId(userId).isPresent()) {
            throw new IllegalStateException("El usuario ya tiene un viaje en curso");
        }
        VehicleSnapshot vehicle = availability.find(vehicleId)
                .orElseThrow(() -> new NoSuchElementException("Vehículo no encontrado: " + vehicleId));
        if (!vehicle.canBeUsedBy(userId)) {
            throw new IllegalStateException("El vehículo " + vehicleId + " no se puede usar ahora (estado "
                    + vehicle.state() + ")");
        }
        Ride ride = repository.save(Ride.start(userId, vehicleId, vehicle.vehicleType(), vehicle.zoneId(),
                vehicle.reservationId()));
        events.publishRideStarted(ride);
        metrics.counter("urbanmove_rides_total", "event", "started", "vehicleType", ride.getVehicleType())
                .increment();
        return ride;
    }

    @Override
    public Ride finishRide(UUID rideId, UUID userId, String destinationZoneId) {
        Ride ride = findOrThrow(rideId);
        if (!ride.belongsTo(userId)) {
            throw new SecurityException("El viaje no pertenece a este usuario");
        }
        boolean validated = validateDestination(destinationZoneId);
        ride.finish(destinationZoneId, validated, Instant.now());
        Ride saved = repository.save(ride);
        events.publishRideFinished(saved);
        metrics.counter("urbanmove_rides_total", "event", "finished", "vehicleType", ride.getVehicleType())
                .increment();
        return saved;
    }

    private boolean validateDestination(String zoneId) {
        ParkingCheck check;
        try {
            check = zones.checkParking(zoneId);
        } catch (DependencyUnavailableException e) {
            LOG.warn("Catálogo de zonas no disponible: se finaliza el viaje sin validar la zona {} "
                    + "(degradación funcional)", zoneId);
            metrics.counter("urbanmove_degraded_operations_total", "operation", "finish_ride",
                    "dependency", "zone-catalog").increment();
            return false;
        }
        if (check == ParkingCheck.UNKNOWN_ZONE) {
            throw new IllegalArgumentException("La zona " + zoneId + " no existe");
        }
        if (check == ParkingCheck.NOT_ALLOWED) {
            throw new IllegalArgumentException("No está permitido aparcar en la zona " + zoneId);
        }
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public Ride getRide(UUID rideId) {
        return findOrThrow(rideId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Ride> getUserRides(UUID userId) {
        return repository.findByUserId(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Ride> getActiveRide(UUID userId) {
        return repository.findInProgressByUserId(userId);
    }

    private Ride findOrThrow(UUID id) {
        return repository.findById(id).orElseThrow(() -> new NoSuchElementException("Viaje no encontrado: " + id));
    }
}
