package com.urbanmove.reservations.application.usecase;

import com.urbanmove.reservations.domain.exception.VehicleAlreadyReservedException;
import com.urbanmove.reservations.domain.exception.VehicleNotAvailableException;
import com.urbanmove.reservations.domain.model.Reservation;
import com.urbanmove.reservations.domain.model.VehicleSnapshot;
import com.urbanmove.reservations.domain.port.in.ReservationUseCase;
import com.urbanmove.reservations.domain.port.out.ReservationEventPublisher;
import com.urbanmove.reservations.domain.port.out.ReservationRepository;
import com.urbanmove.reservations.domain.port.out.VehicleAvailabilityQuery;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Casos de uso de reservas. Orquesta el dominio sin conocer detalles de infraestructura.
 *
 * <p>Garantía de "no reservar dos veces el mismo recurso", en tres capas:
 * <ol>
 *   <li>Disponibilidad debe decir que el recurso está AVAILABLE (no en uso, ni en mantenimiento).</li>
 *   <li>Comprobación de que no hay otra reserva activa en esta base de datos.</li>
 *   <li>Índice único parcial en base de datos (V2) como red de seguridad ante peticiones concurrentes.</li>
 * </ol>
 */
@Service
@Transactional
public class ReservationService implements ReservationUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(ReservationService.class);

    private final ReservationRepository repository;
    private final ReservationEventPublisher eventPublisher;
    private final VehicleAvailabilityQuery availability;
    private final long ttlMinutes;
    private final MeterRegistry metrics;

    public ReservationService(ReservationRepository repository,
                              ReservationEventPublisher eventPublisher,
                              VehicleAvailabilityQuery availability,
                              @Value("${urbanmove.reservation.ttl-minutes:15}") long ttlMinutes,
                              MeterRegistry metrics) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
        this.availability = availability;
        this.ttlMinutes = ttlMinutes;
        this.metrics = metrics;
    }

    @Override
    public Reservation createReservation(UUID userId, UUID vehicleId) {
        VehicleSnapshot vehicle = availability.find(vehicleId)
                .orElseThrow(() -> new NoSuchElementException("Vehículo no encontrado: " + vehicleId));
        if (!vehicle.isAvailable()) {
            throw new VehicleNotAvailableException(vehicleId, vehicle.state());
        }
        if (repository.existsActiveByVehicleId(vehicleId)) {
            throw new VehicleAlreadyReservedException(vehicleId);
        }
        Reservation saved = repository.save(
                Reservation.create(userId, vehicleId, vehicle.zoneId(), vehicle.vehicleType()));
        eventPublisher.publishReservationCreated(saved);
        metrics.counter("urbanmove_reservations_total", "event", "created",
                "vehicleType", saved.getVehicleType() != null ? saved.getVehicleType() : "UNKNOWN").increment();
        return saved;
    }

    @Override
    public Reservation confirmReservation(UUID reservationId, UUID userId) {
        Reservation reservation = findOrThrow(reservationId);
        assertOwner(reservation, userId);
        reservation.confirm();
        Reservation saved = repository.save(reservation);
        eventPublisher.publishReservationConfirmed(saved);
        metrics.counter("urbanmove_reservations_total", "event", "confirmed",
                "vehicleType", saved.getVehicleType() != null ? saved.getVehicleType() : "UNKNOWN").increment();
        return saved;
    }

    @Override
    public Reservation cancelReservation(UUID reservationId, UUID userId) {
        Reservation reservation = findOrThrow(reservationId);
        assertOwner(reservation, userId);
        reservation.cancel();
        Reservation saved = repository.save(reservation);
        eventPublisher.publishReservationCancelled(saved);
        metrics.counter("urbanmove_reservations_total", "event", "cancelled",
                "vehicleType", saved.getVehicleType() != null ? saved.getVehicleType() : "UNKNOWN").increment();
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Reservation> getUserReservations(UUID userId) {
        return repository.findByUserId(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public Reservation getReservation(UUID reservationId) {
        return findOrThrow(reservationId);
    }

    /**
     * La invoca la Lambda reservation-expiry. Expira las reservas PENDING que no se confirmaron a tiempo y las
     * CONFIRMED cuyo viaje no empezó a tiempo (si no, el recurso quedaría bloqueado para siempre). El plazo es el
     * mismo y, al confirmar, vuelve a contar desde cero. Idempotente: solo toca reservas activas.
     */
    @Override
    public int expireUnusedReservations() {
        Instant threshold = Instant.now().minus(ttlMinutes, ChronoUnit.MINUTES);
        List<Reservation> toExpire = new ArrayList<>(repository.findPendingBefore(threshold));
        toExpire.addAll(repository.findConfirmedBefore(threshold));
        for (Reservation r : toExpire) {
            r.expire();
            repository.save(r);
            eventPublisher.publishReservationExpired(r);
            metrics.counter("urbanmove_reservations_total", "event", "expired",
                    "vehicleType", r.getVehicleType() != null ? r.getVehicleType() : "UNKNOWN").increment();
        }
        return toExpire.size();
    }

    /**
     * Consumidor de RideStarted. Si la reserva ya no está activa (p. ej. expiró justo antes) no se considera un
     * error técnico: se registra y se ignora, para no mandar a la DLQ un evento que nunca podrá aplicarse.
     */
    @Override
    public void fulfillReservation(UUID reservationId) {
        repository.findById(reservationId).ifPresentOrElse(reservation -> {
            if (!reservation.isActive()) {
                LOG.warn("RideStarted para la reserva {} en estado {}: se ignora", reservationId,
                        reservation.getStatus());
                return;
            }
            reservation.fulfill();
            repository.save(reservation);
        }, () -> LOG.warn("RideStarted referencia una reserva inexistente: {}", reservationId));
    }

    private Reservation findOrThrow(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Reserva no encontrada: " + id));
    }

    private void assertOwner(Reservation reservation, UUID userId) {
        if (!reservation.getUserId().equals(userId)) {
            throw new SecurityException("El usuario no es propietario de esta reserva.");
        }
    }
}
