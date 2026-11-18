package com.urbanmove.maintenance.domain.port.out;

import com.urbanmove.maintenance.domain.model.Incident;
import com.urbanmove.maintenance.domain.model.MaintenanceOrder;

/** Puerto de salida: eventos de mantenimiento. */
public interface MaintenanceEventPublisher {

    void orderCreated(MaintenanceOrder order);

    void vehicleWithdrawn(MaintenanceOrder order);

    /** CHARGING, REPAIRING o READY_FOR_SERVICE. */
    void vehicleStatusChanged(MaintenanceOrder order, String state);

    void vehicleReturnedToService(MaintenanceOrder order);

    void incidentReported(Incident incident);
}
