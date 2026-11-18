package com.urbanmove.telemetry.domain.port.out;

import com.urbanmove.telemetry.domain.model.VehicleTelemetry;

/** Puerto de salida: eventos VehicleBatteryLow y VehicleFaultDetected. */
public interface TelemetryEventPublisher {

    void batteryLow(VehicleTelemetry telemetry);

    void faultDetected(VehicleTelemetry telemetry);
}
