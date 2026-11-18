package com.urbanmove.inventory.domain.port.out;

import com.urbanmove.inventory.domain.model.Vehicle;

/** Puerto de salida: eventos VehiclePurchased y VehicleRetired. */
public interface InventoryEventPublisher {

    void vehiclePurchased(Vehicle vehicle);

    void vehicleRetired(Vehicle vehicle);
}
