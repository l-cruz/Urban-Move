package com.urbanmove.telemetry.domain.port.out;

import com.urbanmove.telemetry.domain.model.ReadingRecord;
import com.urbanmove.telemetry.domain.model.VehicleTelemetry;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Puerto de salida: estado actual de telemetría y registro de lecturas. */
public interface TelemetryRepository {

    VehicleTelemetry save(VehicleTelemetry telemetry);

    Optional<VehicleTelemetry> findById(UUID vehicleId);

    List<VehicleTelemetry> findAll();

    void appendReading(ReadingRecord reading);

    List<ReadingRecord> recentReadings(UUID vehicleId, int limit);
}
