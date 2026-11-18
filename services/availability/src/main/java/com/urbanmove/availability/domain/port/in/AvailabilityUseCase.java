package com.urbanmove.availability.domain.port.in;

import com.urbanmove.availability.domain.model.StateCount;
import com.urbanmove.availability.domain.model.VehicleAvailability;
import com.urbanmove.availability.domain.model.VehicleState;

import java.util.List;
import java.util.UUID;

/**
 * Puerto de entrada. Las consultas las usa la API REST; los cambios de estado solo llegan por eventos de otros
 * servicios (no hay endpoint para cambiar el estado a mano: así nadie se salta la máquina de estados).
 */
public interface AvailabilityUseCase {

    // ── Consultas ────────────────────────────────────────────────────────────
    List<VehicleAvailability> search(String zoneId, String vehicleType, VehicleState state);

    VehicleAvailability get(UUID vehicleId);

    List<StateCount> summary();

    // ── Reacciones a eventos de dominio ─────────────────────────────────────
    void onVehiclePurchased(UUID vehicleId, String vehicleType, String zoneId);

    void onVehicleReserved(UUID vehicleId, UUID userId, UUID reservationId);

    void onReservationReleased(UUID vehicleId, UUID reservationId);

    void onRideStarted(UUID vehicleId, UUID userId);

    void onRideFinished(UUID vehicleId, String destinationZoneId);

    void onBatteryLow(UUID vehicleId);

    void onWithdrawnForMaintenance(UUID vehicleId);

    void onMaintenanceStatusChanged(UUID vehicleId, VehicleState state);

    void onReturnedToService(UUID vehicleId, String zoneId);

    void onRelocated(List<UUID> vehicleIds, String targetZoneId);

    void onRetired(UUID vehicleId);
}
