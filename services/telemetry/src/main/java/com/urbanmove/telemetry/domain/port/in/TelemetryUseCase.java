package com.urbanmove.telemetry.domain.port.in;

import com.urbanmove.telemetry.domain.model.Reading;
import com.urbanmove.telemetry.domain.model.ReadingRecord;
import com.urbanmove.telemetry.domain.model.VehicleTelemetry;

import java.util.List;
import java.util.UUID;

/** Puerto de entrada de telemetría. */
public interface TelemetryUseCase {

    VehicleTelemetry recordReading(UUID vehicleId, Reading reading);

    VehicleTelemetry get(UUID vehicleId);

    /** Recursos con batería baja, avería o demasiados usos (app de mantenimiento). */
    List<VehicleTelemetry> alerts();

    List<ReadingRecord> recentReadings(UUID vehicleId, int limit);

    void onVehiclePurchased(UUID vehicleId, String vehicleType, String zoneId);

    void onRideFinished(UUID vehicleId, String destinationZoneId);

    void onReturnedToService(UUID vehicleId, String orderType);
}
