package com.urbanmove.reservations.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Agregado raíz del dominio de reservas.
 * Representa la reserva de un vehículo (bicicleta o patinete) por un usuario.
 *
 * <p>Ciclo de vida: PENDING → CONFIRMED → FULFILLED (el viaje ha empezado). Desde PENDING o CONFIRMED también
 * puede pasar a CANCELLED (usuario) o a EXPIRED (timeout: no se confirmó a tiempo, o se confirmó pero no se inició
 * el viaje). FULFILLED libera el índice único de "una reserva activa por recurso", así el recurso puede volver a
 * reservarse cuando termine el viaje.
 */
public class Reservation {

    public static final String UNKNOWN_TYPE = "UNKNOWN";

    private final UUID id;
    private final UUID userId;
    private final UUID vehicleId;
    private final String zoneId;
    private final String vehicleType;
    private ReservationStatus status;
    private final Instant createdAt;
    private Instant confirmedAt;
    private Instant cancelledAt;
    private Instant expiredAt;
    private Instant fulfilledAt;

    /** Constructor de fábrica para nueva reserva. */
    public static Reservation create(UUID userId, UUID vehicleId, String zoneId, String vehicleType) {
        return new Reservation(UUID.randomUUID(), userId, vehicleId, zoneId,
                vehicleType == null ? UNKNOWN_TYPE : vehicleType, ReservationStatus.PENDING, Instant.now(),
                null, null, null, null);
    }

    public static Reservation create(UUID userId, UUID vehicleId, String zoneId) {
        return create(userId, vehicleId, zoneId, UNKNOWN_TYPE);
    }

    /** Reconstruye una reserva ya persistida (usado por el adaptador de persistencia). */
    public static Reservation restore(UUID id, UUID userId, UUID vehicleId, String zoneId, String vehicleType,
                                      ReservationStatus status, Instant createdAt, Instant confirmedAt,
                                      Instant cancelledAt, Instant expiredAt, Instant fulfilledAt) {
        return new Reservation(id, userId, vehicleId, zoneId, vehicleType, status, createdAt, confirmedAt,
                cancelledAt, expiredAt, fulfilledAt);
    }

    private Reservation(UUID id, UUID userId, UUID vehicleId, String zoneId, String vehicleType,
                        ReservationStatus status, Instant createdAt, Instant confirmedAt, Instant cancelledAt,
                        Instant expiredAt, Instant fulfilledAt) {
        this.id = id;
        this.userId = userId;
        this.vehicleId = vehicleId;
        this.zoneId = zoneId;
        this.vehicleType = vehicleType;
        this.status = status;
        this.createdAt = createdAt;
        this.confirmedAt = confirmedAt;
        this.cancelledAt = cancelledAt;
        this.expiredAt = expiredAt;
        this.fulfilledAt = fulfilledAt;
    }

    /** Confirma la reserva. Solo permitido desde estado PENDING. */
    public void confirm() {
        if (status != ReservationStatus.PENDING) {
            throw new IllegalStateException("Solo se puede confirmar una reserva PENDING. Estado actual: " + status);
        }
        this.status = ReservationStatus.CONFIRMED;
        this.confirmedAt = Instant.now();
    }

    /** Cancela la reserva por acción del usuario. */
    public void cancel() {
        if (!isActive()) {
            throw new IllegalStateException("La reserva ya no está activa. Estado actual: " + status);
        }
        this.status = ReservationStatus.CANCELLED;
        this.cancelledAt = Instant.now();
    }

    /** Expira automáticamente la reserva si no se confirmó a tiempo o si, ya confirmada, no se inició el viaje. */
    public void expire() {
        if (!isActive()) {
            throw new IllegalStateException("Solo se pueden expirar reservas activas. Estado: " + status);
        }
        this.status = ReservationStatus.EXPIRED;
        this.expiredAt = Instant.now();
    }

    /** El usuario ha empezado el viaje con el recurso reservado (evento RideStarted). */
    public void fulfill() {
        if (!isActive()) {
            throw new IllegalStateException("No se puede completar una reserva en estado " + status);
        }
        this.status = ReservationStatus.FULFILLED;
        this.fulfilledAt = Instant.now();
    }

    public boolean isActive() {
        return status == ReservationStatus.PENDING || status == ReservationStatus.CONFIRMED;
    }

    // ── Getters ──────────────────────────────────────────────────────────────
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getVehicleId() { return vehicleId; }
    public String getZoneId() { return zoneId; }
    public String getVehicleType() { return vehicleType; }
    public ReservationStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getConfirmedAt() { return confirmedAt; }
    public Instant getCancelledAt() { return cancelledAt; }
    public Instant getExpiredAt() { return expiredAt; }
    public Instant getFulfilledAt() { return fulfilledAt; }
}
