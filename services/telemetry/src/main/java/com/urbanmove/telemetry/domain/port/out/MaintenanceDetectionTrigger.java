package com.urbanmove.telemetry.domain.port.out;

import com.urbanmove.telemetry.domain.model.VehicleTelemetry;

/**
 * Dispara la Lambda maintenance-detection con la lectura. Nunca lanza excepciones: si la Lambda no está disponible
 * el sistema sigue funcionando gracias a que maintenance consume también los eventos de telemetría.
 */
public interface MaintenanceDetectionTrigger {

    void requestCheck(VehicleTelemetry telemetry);
}
