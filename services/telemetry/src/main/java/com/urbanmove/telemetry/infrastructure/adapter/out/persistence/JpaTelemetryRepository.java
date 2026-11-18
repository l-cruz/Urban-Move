package com.urbanmove.telemetry.infrastructure.adapter.out.persistence;

import com.urbanmove.telemetry.domain.model.ReadingRecord;
import com.urbanmove.telemetry.domain.model.VehicleTelemetry;
import com.urbanmove.telemetry.domain.port.out.TelemetryRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Adaptador de salida: telemetría con Spring Data JPA. */
@Component
public class JpaTelemetryRepository implements TelemetryRepository {

    private final SpringDataTelemetryRepository telemetry;
    private final SpringDataReadingRepository readings;

    public JpaTelemetryRepository(SpringDataTelemetryRepository telemetry, SpringDataReadingRepository readings) {
        this.telemetry = telemetry;
        this.readings = readings;
    }

    @Override
    public VehicleTelemetry save(VehicleTelemetry t) {
        return toDomain(telemetry.save(new TelemetryEntity(t.getVehicleId(), t.getVehicleType(), t.getZoneId(),
                t.getBatteryLevel(), t.getLatitude(), t.getLongitude(), t.getKmTotal(), t.getUsesSinceReview(),
                t.isHasFault(), t.isLowBatteryNotified(), t.getLastReadingAt())));
    }

    @Override
    public Optional<VehicleTelemetry> findById(UUID vehicleId) {
        return telemetry.findById(vehicleId).map(JpaTelemetryRepository::toDomain);
    }

    @Override
    public List<VehicleTelemetry> findAll() {
        return telemetry.findAll().stream().map(JpaTelemetryRepository::toDomain).toList();
    }

    @Override
    public void appendReading(ReadingRecord r) {
        readings.save(new ReadingEntity(r.vehicleId(), r.batteryLevel(), r.latitude(), r.longitude(), r.zoneId(),
                r.kmDelta(), r.hasFault(), r.recordedAt()));
    }

    @Override
    public List<ReadingRecord> recentReadings(UUID vehicleId, int limit) {
        return readings.findByVehicleIdOrderByRecordedAtDesc(vehicleId, PageRequest.of(0, limit)).stream()
                .map(e -> new ReadingRecord(e.getVehicleId(), e.getBatteryLevel(), e.getLatitude(),
                        e.getLongitude(), e.getZoneId(), e.getKmDelta(), e.getHasFault(), e.getRecordedAt()))
                .toList();
    }

    private static VehicleTelemetry toDomain(TelemetryEntity e) {
        return VehicleTelemetry.restore(e.getVehicleId(), e.getVehicleType(), e.getZoneId(), e.getBatteryLevel(),
                e.getLatitude(), e.getLongitude(), e.getKmTotal(), e.getUsesSinceReview(), e.isHasFault(),
                e.isLowBatteryNotified(), e.getLastReadingAt());
    }
}
