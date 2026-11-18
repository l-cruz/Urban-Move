package com.urbanmove.relocation.infrastructure.adapter.in.rest;

import com.urbanmove.common.web.InternalTokenVerifier;
import com.urbanmove.relocation.domain.port.in.RelocationUseCase;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint interno que llama la Lambda relocation-proposer cuando el data mart de demanda detecta una zona en
 * déficit. Idempotente por zona de destino: 201 si crea la orden, 200 si ya había una abierta.
 */
@Hidden
@RestController
@RequestMapping("/internal/relocation-orders")
public class InternalRelocationController {

    private final RelocationUseCase useCase;
    private final InternalTokenVerifier tokenVerifier;

    public InternalRelocationController(RelocationUseCase useCase, InternalTokenVerifier tokenVerifier) {
        this.useCase = useCase;
        this.tokenVerifier = tokenVerifier;
    }

    @PostMapping
    public ResponseEntity<RelocationController.OrderResponse> propose(
            @RequestHeader(value = InternalTokenVerifier.HEADER, required = false) String token,
            @Valid @RequestBody ProposalRequest request) {
        tokenVerifier.verify(token);
        RelocationUseCase.ProposalResult result = useCase.propose(request.targetZoneId(), request.sourceZoneId(),
                request.reason());
        return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(RelocationController.OrderResponse.from(result.order()));
    }

    public record ProposalRequest(@NotBlank String targetZoneId, @NotBlank String sourceZoneId, String reason) { }
}
