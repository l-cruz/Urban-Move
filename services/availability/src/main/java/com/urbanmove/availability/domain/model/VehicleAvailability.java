package com.urbanmove.availability.domain.model;

import java.time.Instant;
import java.util.Arrays;
import java.util.Objects;
import java.util.UUID;

/**
 * Agregado raíz: estado operativo de un recurso. Aquí vive la máquina de estados del enunciado (sección 5); cada
 * método corresponde a un evento de dominio y rechaza las transiciones no permitidas.
 *
 * <p>Este servicio no guarda datos administrativos (modelo, fecha de compra: inventory) ni reservas (reservations):
 * solo lo necesario para decidir si un recurso puede reservarse o usarse ahora.
 */
public class VehicleAvailability {

    private final UUID vehicleId;
    private final String vehicleType;
    private String zoneId;
    private VehicleState state;
    private UUID reservedBy;
    private UUID reservationId;
    private Instant updatedAt;

    public static VehicleAvailability register(UUID vehicleId, String vehicleType, String zoneId) {
        return new VehicleAvailability(vehicleId, vehicleType, zoneId, VehicleState.AVAILABLE, null, null,
                Instant.now());
    }

    public static VehicleAvailability restore(UUID vehicleId, String vehicleType, String zoneId, VehicleState state,
                                              UUID reservedBy, UUID reservationId, Instant updatedAt) {
        return new VehicleAvailability(vehicleId, vehicleType, zoneId, state, reservedBy, reservationId, updatedAt);
    }

    private VehicleAvailability(UUID vehicleId, String vehicleType, String zoneId, VehicleState state,
                                UUID reservedBy, UUID reservationId, Instant updatedAt) {
        this.vehicleId = vehicleId;
        this.vehicleType = vehicleType;
        this.zoneId = zoneId;
        this.state = state;
        this.reservedBy = reservedBy;
        this.reservationId = reservationId;
        this.updatedAt = updatedAt;
    }

    /** VehicleReserved: AVAILABLE → RESERVED. */
    public void reserve(UUID userId, UUID newReservationId) {
        move("reservar", VehicleState.RESERVED, VehicleState.AVAILABLE);
        this.reservedBy = userId;
        this.reservationId = newReservationId;
    }

    /** ReservationCancelled / ReservationExpired: RESERVED → AVAILABLE (solo si es la misma reserva). */
    public void releaseReservation(UUID releasedReservationId) {
        if (state == VehicleState.RESERVED && reservationId != null && releasedReservationId != null
                && !reservationId.equals(releasedReservationId)) {
            throw new InvalidTransitionException("La reserva " + releasedReservationId
                    + " no es la reserva activa del recurso " + vehicleId);
        }
        move("liberar reserva", VehicleState.AVAILABLE, VehicleState.RESERVED);
        clearReservation();
    }

    /** RideStarted: AVAILABLE o RESERVED (por el mismo usuario) → IN_USE. */
    public void startRide(UUID userId) {
        if (state == VehicleState.RESERVED && !Objects.equals(reservedBy, userId)) {
            throw new InvalidTransitionException("El recurso " + vehicleId + " está reservado por otro usuario");
        }
        move("iniciar viaje", VehicleState.IN_USE, VehicleState.AVAILABLE, VehicleState.RESERVED);
        clearReservation();
    }

    /**
     * RideFinished: IN_USE → AVAILABLE en la zona de destino. Si durante el viaje bajó la batería (LOW_BATTERY),
     * se queda en LOW_BATTERY pero se actualiza la zona: mantenimiento tiene que saber dónde recogerlo.
     */
    public void finishRide(String destinationZoneId) {
        if (state == VehicleState.LOW_BATTERY) {
            relocateTo(destinationZoneId);
            touch();
            return;
        }
        move("finalizar viaje", VehicleState.AVAILABLE, VehicleState.IN_USE);
        relocateTo(destinationZoneId);
    }

    /** VehicleBatteryLow: AVAILABLE o IN_USE → LOW_BATTERY. */
    public void markLowBattery() {
        move("batería baja", VehicleState.LOW_BATTERY, VehicleState.AVAILABLE, VehicleState.IN_USE);
    }

    /** VehicleWithdrawnForMaintenance: AVAILABLE o LOW_BATTERY → WITHDRAWN. */
    public void withdraw() {
        move("retirar", VehicleState.WITHDRAWN, VehicleState.AVAILABLE, VehicleState.LOW_BATTERY);
    }

    /** VehicleMaintenanceStatusChanged: WITHDRAWN → CHARGING/REPAIRING → READY_FOR_SERVICE. */
    public void maintenanceStatus(VehicleState target) {
        switch (target) {
            case CHARGING, REPAIRING -> move("iniciar tarea", target, VehicleState.WITHDRAWN);
            case READY_FOR_SERVICE -> move("terminar tarea", target, VehicleState.CHARGING, VehicleState.REPAIRING);
            default -> throw new InvalidTransitionException(vehicleId, state, "estado de mantenimiento " + target);
        }
    }

    /** VehicleReturnedToService: READY_FOR_SERVICE → AVAILABLE (opcionalmente en otra zona). */
    public void returnToService(String newZoneId) {
        move("volver a servicio", VehicleState.AVAILABLE, VehicleState.READY_FOR_SERVICE);
        relocateTo(newZoneId);
    }

    /** RelocationOrderCompleted: un recurso AVAILABLE se ha movido físicamente a otra zona. */
    public void relocate(String newZoneId) {
        if (state != VehicleState.AVAILABLE) {
            throw new InvalidTransitionException(vehicleId, state, "recolocar");
        }
        relocateTo(newZoneId);
        touch();
    }

    /** VehicleRetired: cualquier estado salvo IN_USE → RETIRED. */
    public void retire() {
        if (state == VehicleState.IN_USE || state == VehicleState.RETIRED) {
            throw new InvalidTransitionException(vehicleId, state, "dar de baja");
        }
        state = VehicleState.RETIRED;
        clearReservation();
        touch();
    }

    private void move(String action, VehicleState target, VehicleState... allowedFrom) {
        if (Arrays.stream(allowedFrom).noneMatch(s -> s == state)) {
            throw new InvalidTransitionException(vehicleId, state, action);
        }
        state = target;
        touch();
    }

    private void relocateTo(String newZoneId) {
        if (newZoneId != null && !newZoneId.isBlank()) {
            this.zoneId = newZoneId;
        }
    }

    private void clearReservation() {
        reservedBy = null;
        reservationId = null;
    }

    private void touch() {
        updatedAt = Instant.now();
    }

    public UUID getVehicleId() { return vehicleId; }
    public String getVehicleType() { return vehicleType; }
    public String getZoneId() { return zoneId; }
    public VehicleState getState() { return state; }
    public UUID getReservedBy() { return reservedBy; }
    public UUID getReservationId() { return reservationId; }
    public Instant getUpdatedAt() { return updatedAt; }
}
