package com.urbanmove.rides.infrastructure.adapter.in.rest;

import com.urbanmove.rides.domain.model.Ride;
import com.urbanmove.rides.domain.model.RideStatus;
import com.urbanmove.rides.domain.port.in.RideUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** API REST de viajes. */
@RestController
@RequestMapping("/api/v1/rides")
@Tag(name = "Rides", description = "Inicio y fin de viajes")
public class RideController {

    private final RideUseCase useCase;

    public RideController(RideUseCase useCase) {
        this.useCase = useCase;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Iniciar un viaje (recurso disponible o reservado por el mismo usuario)")
    public RideResponse start(@Valid @RequestBody StartRideRequest request) {
        return RideResponse.from(useCase.startRide(request.userId(), request.vehicleId()));
    }

    @PostMapping("/{rideId}/finish")
    @Operation(summary = "Finalizar un viaje indicando la zona de destino")
    public RideResponse finish(@PathVariable UUID rideId, @RequestHeader("X-User-Id") UUID userId,
                               @Valid @RequestBody FinishRideRequest request) {
        return RideResponse.from(useCase.finishRide(rideId, userId, request.destinationZoneId()));
    }

    @GetMapping("/{rideId}")
    @Operation(summary = "Detalle de un viaje")
    public RideResponse get(@PathVariable UUID rideId) {
        return RideResponse.from(useCase.getRide(rideId));
    }

    @GetMapping("/user/{userId}")
    @Operation(summary = "Viajes de un usuario (más recientes primero)")
    public List<RideResponse> userRides(@PathVariable UUID userId) {
        return useCase.getUserRides(userId).stream().map(RideResponse::from).toList();
    }

    @GetMapping("/user/{userId}/active")
    @Operation(summary = "Viaje en curso del usuario (404 si no tiene)")
    public ResponseEntity<RideResponse> active(@PathVariable UUID userId) {
        return useCase.getActiveRide(userId).map(RideResponse::from).map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    public record StartRideRequest(@NotNull UUID userId, @NotNull UUID vehicleId) { }

    public record FinishRideRequest(@NotBlank String destinationZoneId) { }

    public record RideResponse(UUID id, UUID userId, UUID vehicleId, String vehicleType, UUID reservationId,
                               String originZoneId, String destinationZoneId, RideStatus status, Instant startedAt,
                               Instant finishedAt, Long durationSeconds, BigDecimal cost,
                               Boolean destinationValidated) {
        static RideResponse from(Ride r) {
            return new RideResponse(r.getId(), r.getUserId(), r.getVehicleId(), r.getVehicleType(),
                    r.getReservationId(), r.getOriginZoneId(), r.getDestinationZoneId(), r.getStatus(),
                    r.getStartedAt(), r.getFinishedAt(), r.getDurationSeconds(), r.getCost(),
                    r.getDestinationValidated());
        }
    }
}
