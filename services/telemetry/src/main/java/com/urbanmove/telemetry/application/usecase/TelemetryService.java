package com.urbanmove.telemetry.application.usecase;

import com.urbanmove.telemetry.domain.model.Reading;
import com.urbanmove.telemetry.domain.model.ReadingRecord;
import com.urbanmove.telemetry.domain.model.TelemetryRules;
import com.urbanmove.telemetry.domain.model.VehicleTelemetry;
import com.urbanmove.telemetry.domain.port.in.TelemetryUseCase;
import com.urbanmove.telemetry.domain.port.out.MaintenanceDetectionTrigger;
import com.urbanmove.telemetry.domain.port.out.TelemetryEventPublisher;
import com.urbanmove.telemetry.domain.port.out.TelemetryRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

/** Casos de uso de telemetría. */
@Service
@Transactional
public class TelemetryService implements TelemetryUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(TelemetryService.class);

    private final TelemetryRepository repository;
    private final TelemetryEventPublisher events;
    private final MaintenanceDetectionTrigger detection;
    private final TelemetryRules rules;

    public TelemetryService(TelemetryRepository repository, TelemetryEventPublisher events,
                            MaintenanceDetectionTrigger detection,
                            @Value("${urbanmove.telemetry.low-battery-threshold:20}") int lowBattery,
                            @Value("${urbanmove.telemetry.max-uses-since-review:50}") int maxUses) {
        this.repository = repository;
        this.events = events;
        this.detection = detection;
        this.rules = new TelemetryRules(lowBattery, maxUses);
    }

    @Override
    public VehicleTelemetry recordReading(UUID vehicleId, Reading reading) {
        VehicleTelemetry telemetry = get(vehicleId);
        VehicleTelemetry.ReadingOutcome outcome = telemetry.applyReading(reading, rules);
        VehicleTelemetry saved = repository.save(telemetry);
        repository.appendReading(new ReadingRecord(vehicleId, reading.batteryLevel(), reading.latitude(),
                reading.longitude(), reading.zoneId(), reading.kmDelta(), reading.hasFault(), Instant.now()));

        if (outcome.batteryBecameLow()) {
            events.batteryLow(saved);
        }
        if (outcome.faultDetected()) {
            events.faultDetected(saved);
        }
        if (outcome.needsMaintenance()) {
            LOG.info("Recurso {} necesita mantenimiento (batería={} avería={} usos={})", vehicleId,
                    saved.getBatteryLevel(), saved.isHasFault(), saved.getUsesSinceReview());
            detection.requestCheck(saved);
        }
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleTelemetry get(UUID vehicleId) {
        return repository.findById(vehicleId)
                .orElseThrow(() -> new NoSuchElementException("Recurso sin telemetría registrada: " + vehicleId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<VehicleTelemetry> alerts() {
        return repository.findAll().stream()
                .filter(t -> t.needsMaintenance(rules))
                .sorted(Comparator.comparingInt(VehicleTelemetry::getBatteryLevel))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReadingRecord> recentReadings(UUID vehicleId, int limit) {
        return repository.recentReadings(vehicleId, Math.max(1, Math.min(limit, 200)));
    }

    @Override
    public void onVehiclePurchased(UUID vehicleId, String vehicleType, String zoneId) {
        if (repository.findById(vehicleId).isEmpty()) {
            repository.save(VehicleTelemetry.register(vehicleId, vehicleType, zoneId));
        }
    }

    @Override
    public void onRideFinished(UUID vehicleId, String destinationZoneId) {
        repository.findById(vehicleId).ifPresent(t -> {
            t.rideFinished(destinationZoneId);
            repository.save(t);
            if (t.getUsesSinceReview() == rules.maxUsesSinceReview()) {
                detection.requestCheck(t);
            }
        });
    }

    @Override
    public void onReturnedToService(UUID vehicleId, String orderType) {
        repository.findById(vehicleId).ifPresent(t -> {
            t.returnedToService(orderType);
            repository.save(t);
        });
    }
}
