package com.urbanmove.reservations.infrastructure.adapter.in.rest;

import com.urbanmove.common.web.InternalTokenVerifier;
import com.urbanmove.reservations.domain.port.in.ReservationUseCase;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Endpoints internos (no son API pública): los invocan las Lambdas. Protegidos con un token compartido
 * en la cabecera X-Internal-Token (401 si falta o no coincide). No se exponen en Swagger.
 */
@Hidden
@RestController
@RequestMapping("/internal/reservations")
public class InternalReservationController {

    private final ReservationUseCase useCase;
    private final InternalTokenVerifier tokenVerifier;

    public InternalReservationController(ReservationUseCase useCase, InternalTokenVerifier tokenVerifier) {
        this.useCase = useCase;
        this.tokenVerifier = tokenVerifier;
    }

    @PostMapping("/expire")
    public Map<String, Integer> expire(
            @RequestHeader(value = InternalTokenVerifier.HEADER, required = false) String token) {
        tokenVerifier.verify(token);
        return Map.of("expired", useCase.expirePendingReservations());
    }
}
