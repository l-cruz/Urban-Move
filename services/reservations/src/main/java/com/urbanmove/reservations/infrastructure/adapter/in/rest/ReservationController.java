package com.urbanmove.reservations.infrastructure.adapter.in.rest;

import com.urbanmove.reservations.domain.model.Reservation;
import com.urbanmove.reservations.domain.port.in.ReservationUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Adaptador REST de entrada para el microservicio de reservas.
 * Traduce peticiones HTTP al puerto de entrada {@link ReservationUseCase}.
 */
@RestController
@RequestMapping("/api/v1/reservations")
@Tag(name = "Reservations", description = "Gestión de reservas de vehículos")
public class ReservationController {

    private final ReservationUseCase reservationUseCase;

    public ReservationController(ReservationUseCase reservationUseCase) {
        this.reservationUseCase = reservationUseCase;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear una nueva reserva")
    public ReservationResponse createReservation(@Valid @RequestBody CreateReservationRequest request) {
        Reservation reservation = reservationUseCase.createReservation(request.userId(), request.vehicleId());
        return ReservationResponse.from(reservation);
    }

    @PatchMapping("/{id}/confirm")
    @Operation(summary = "Confirmar una reserva pendiente")
    public ReservationResponse confirmReservation(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId) {
        return ReservationResponse.from(reservationUseCase.confirmReservation(id, userId));
    }

    @PatchMapping("/{id}/cancel")
    @Operation(summary = "Cancelar una reserva")
    public ReservationResponse cancelReservation(
            @PathVariable UUID id,
            @RequestHeader("X-User-Id") UUID userId) {
        return ReservationResponse.from(reservationUseCase.cancelReservation(id, userId));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Obtener detalles de una reserva")
    public ReservationResponse getReservation(@PathVariable UUID id) {
        return ReservationResponse.from(reservationUseCase.getReservation(id));
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "Historial de reservas de un usuario")
    public List<ReservationResponse> getUserReservations(@PathVariable UUID userId) {
        return reservationUseCase.getUserReservations(userId)
                .stream()
                .map(ReservationResponse::from)
                .toList();
    }
}

