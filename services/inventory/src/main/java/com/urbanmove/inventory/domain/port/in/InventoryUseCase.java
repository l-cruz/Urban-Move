package com.urbanmove.inventory.domain.port.in;

import com.urbanmove.inventory.domain.model.AdminStatus;
import com.urbanmove.inventory.domain.model.Vehicle;
import com.urbanmove.inventory.domain.model.VehicleType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Puerto de entrada: inventario y adquisiciones. */
public interface InventoryUseCase {

    /** Registra la compra de uno o varios recursos iguales; publica un VehiclePurchased por cada uno. */
    List<Vehicle> purchase(PurchaseCommand command);

    List<Vehicle> list(VehicleType type, AdminStatus status);

    Vehicle get(UUID vehicleId);

    /** Baja definitiva. No se permite si el recurso está en un viaje (lo consulta en availability). */
    Vehicle retire(UUID vehicleId, String reason);

    record PurchaseCommand(VehicleType type, String model, LocalDate purchaseDate, BigDecimal purchasePrice,
                           String supplier, String zoneId, int quantity) { }
}
