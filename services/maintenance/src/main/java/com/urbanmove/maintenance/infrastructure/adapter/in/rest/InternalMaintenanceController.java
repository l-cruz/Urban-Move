package com.urbanmove.maintenance.infrastructure.adapter.in.rest;

import com.urbanmove.common.web.InternalTokenVerifier;
import com.urbanmove.maintenance.domain.port.in.MaintenanceUseCase;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Endpoint interno que llama la Lambda maintenance-detection. Idempotente por recurso: 201 si crea la orden,
 * 200 si el recurso ya tenía una abierta (la Lambda puede reintentar sin duplicar).
 */
@Hidden
@RestController
@RequestMapping("/internal/maintenance-orders")
public class InternalMaintenanceController {

    private final MaintenanceUseCase useCase;
    private final InternalTokenVerifier tokenVerifier;

    public InternalMaintenanceController(MaintenanceUseCase useCase, InternalTokenVerifier tokenVerifier) {
        this.useCase = useCase;
        this.tokenVerifier = tokenVerifier;
    }

    @PostMapping
    public ResponseEntity<MaintenanceController.OrderResponse> request(
            @RequestHeader(value = InternalTokenVerifier.HEADER, required = false) String token,
            @Valid @RequestBody DetectionRequest request) {
        tokenVerifier.verify(token);
        MaintenanceUseCase.RequestResult result = useCase.requestOrder(request.vehicleId(), request.reason());
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(MaintenanceController.OrderResponse.from(result.order()));
    }

    public record DetectionRequest(@NotNull UUID vehicleId, @NotBlank String reason) { }
}
