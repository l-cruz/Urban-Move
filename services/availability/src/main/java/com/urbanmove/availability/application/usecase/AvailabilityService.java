package com.urbanmove.availability.application.usecase;

import com.urbanmove.availability.domain.model.InvalidTransitionException;
import com.urbanmove.availability.domain.model.StateCount;
import com.urbanmove.availability.domain.model.VehicleAvailability;
import com.urbanmove.availability.domain.model.VehicleState;
import com.urbanmove.availability.domain.port.in.AvailabilityUseCase;
import com.urbanmove.availability.domain.port.out.VehicleAvailabilityRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Casos de uso de disponibilidad.
 *
 * <p>Una transición rechazada (p. ej. RideFinished de un recurso que no estaba IN_USE) no es un fallo técnico:
 * reintentarla nunca funcionará. Se registra en el log (con el correlationId del evento) y en la métrica
 * {@code urbanmove_state_transitions_total{result="rejected"}}, y el evento se da por consumido en vez de
 * mandarlo a la DLQ. Los fallos técnicos (base de datos caída) sí se propagan y acaban en la DLQ.
 */
@Service
@Transactional
public class AvailabilityService implements AvailabilityUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(AvailabilityService.class);

    private final VehicleAvailabilityRepository repository;
    private final MeterRegistry metrics;

    public AvailabilityService(VehicleAvailabilityRepository repository, MeterRegistry metrics) {
        this.repository = repository;
        this.metrics = metrics;
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleAvailability> search(String zoneId, String vehicleType, VehicleState state) {
        List<VehicleAvailability> base = zoneId == null || zoneId.isBlank()
                ? repository.findAll() : repository.findByZoneId(zoneId);
        return base.stream()
                .filter(v -> vehicleType == null || vehicleType.isBlank()
                        || vehicleType.equalsIgnoreCase(v.getVehicleType()))
                .filter(v -> state == null || v.getState() == state)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleAvailability get(UUID vehicleId) {
        return repository.findById(vehicleId)
                .orElseThrow(() -> new NoSuchElementException("Recurso no encontrado: " + vehicleId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<StateCount> summary() {
        return repository.countByZoneTypeAndState();
    }

    @Override
    public void onVehiclePurchased(UUID vehicleId, String vehicleType, String zoneId) {
        if (repository.existsById(vehicleId)) {
            LOG.info("VehiclePurchased de un recurso ya registrado ({}): sin cambios", vehicleId);
            return;
        }
        repository.save(VehicleAvailability.register(vehicleId, vehicleType, zoneId));
        count("VehiclePurchased", "applied");
    }

    @Override
    public void onVehicleReserved(UUID vehicleId, UUID userId, UUID reservationId) {
        transition(vehicleId, "VehicleReserved", v -> v.reserve(userId, reservationId));
    }

    @Override
    public void onReservationReleased(UUID vehicleId, UUID reservationId) {
        transition(vehicleId, "ReservationReleased", v -> v.releaseReservation(reservationId));
    }

    @Override
    public void onRideStarted(UUID vehicleId, UUID userId) {
        transition(vehicleId, "RideStarted", v -> v.startRide(userId));
    }

    @Override
    public void onRideFinished(UUID vehicleId, String destinationZoneId) {
        transition(vehicleId, "RideFinished", v -> v.finishRide(destinationZoneId));
    }

    @Override
    public void onBatteryLow(UUID vehicleId) {
        transition(vehicleId, "VehicleBatteryLow", VehicleAvailability::markLowBattery);
    }

    @Override
    public void onWithdrawnForMaintenance(UUID vehicleId) {
        transition(vehicleId, "VehicleWithdrawnForMaintenance", VehicleAvailability::withdraw);
    }

    @Override
    public void onMaintenanceStatusChanged(UUID vehicleId, VehicleState state) {
        transition(vehicleId, "VehicleMaintenanceStatusChanged", v -> v.maintenanceStatus(state));
    }

    @Override
    public void onReturnedToService(UUID vehicleId, String zoneId) {
        transition(vehicleId, "VehicleReturnedToService", v -> v.returnToService(zoneId));
    }

    @Override
    public void onRelocated(List<UUID> vehicleIds, String targetZoneId) {
        for (UUID vehicleId : vehicleIds) {
            transition(vehicleId, "RelocationOrderCompleted", v -> v.relocate(targetZoneId));
        }
    }

    @Override
    public void onRetired(UUID vehicleId) {
        transition(vehicleId, "VehicleRetired", VehicleAvailability::retire);
    }

    private void transition(UUID vehicleId, String event, Consumer<VehicleAvailability> change) {
        VehicleAvailability vehicle = repository.findById(vehicleId).orElse(null);
        if (vehicle == null) {
            LOG.warn("{} sobre un recurso desconocido {}: se ignora", event, vehicleId);
            count(event, "unknown_vehicle");
            return;
        }
        VehicleState before = vehicle.getState();
        try {
            change.accept(vehicle);
        } catch (InvalidTransitionException e) {
            LOG.warn("Transición rechazada ({}): {}", event, e.getMessage());
            count(event, "rejected");
            return;
        }
        repository.save(vehicle);
        count(event, "applied");
        LOG.info("Recurso {}: {} -> {} ({})", vehicleId, before, vehicle.getState(), event);
    }

    private void count(String event, String result) {
        metrics.counter("urbanmove_state_transitions_total", "event", event, "result", result).increment();
    }
}
