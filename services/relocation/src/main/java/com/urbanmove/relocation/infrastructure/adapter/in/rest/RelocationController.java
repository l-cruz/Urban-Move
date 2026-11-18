package com.urbanmove.relocation.infrastructure.adapter.in.rest;

import com.urbanmove.relocation.domain.model.RelocationOrder;
import com.urbanmove.relocation.domain.model.RelocationStatus;
import com.urbanmove.relocation.domain.port.in.RelocationUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** API de la app de mantenimiento/operaciones para las órdenes de recolocación. */
@RestController
@RequestMapping("/api/v1/relocation/orders")
@Tag(name = "Relocation", description = "Órdenes de recolocación entre zonas")
public class RelocationController {

    private final RelocationUseCase useCase;

    public RelocationController(RelocationUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    @Operation(summary = "Listar órdenes de recolocación (opcionalmente por estado)")
    public List<OrderResponse> list(@RequestParam(required = false) RelocationStatus status) {
        return useCase.list(status).stream().map(OrderResponse::from).toList();
    }

    @GetMapping("/stats")
    @Operation(summary = "Número de órdenes por estado (dashboard)")
    public Map<RelocationStatus, Long> stats() {
        return useCase.stats();
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Detalle de una orden")
    public OrderResponse get(@PathVariable UUID orderId) {
        return OrderResponse.from(useCase.get(orderId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear una orden a mano (operaciones)")
    public OrderResponse create(@Valid @RequestBody CreateRequest r) {
        return OrderResponse.from(useCase.create(r.sourceZoneId(), r.targetZoneId(), r.vehiclesToMove(),
                r.reason()));
    }

    @PostMapping("/{orderId}/assign")
    @Operation(summary = "Marcar como asignada")
    public OrderResponse assign(@PathVariable UUID orderId, @Valid @RequestBody AssignRequest r) {
        return OrderResponse.from(useCase.assign(orderId, r.assignee()));
    }

    @PostMapping("/{orderId}/start")
    @Operation(summary = "Marcar como en curso")
    public OrderResponse start(@PathVariable UUID orderId) {
        return OrderResponse.from(useCase.start(orderId));
    }

    @PostMapping("/{orderId}/complete")
    @Operation(summary = "Marcar como completada indicando los recursos movidos")
    public OrderResponse complete(@PathVariable UUID orderId, @RequestBody(required = false) CompleteRequest r) {
        return OrderResponse.from(useCase.complete(orderId, r == null ? null : r.vehicleIds()));
    }

    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "Cancelar una orden que aún no está en curso")
    public OrderResponse cancel(@PathVariable UUID orderId) {
        return OrderResponse.from(useCase.cancel(orderId));
    }

    public record CreateRequest(@NotBlank String sourceZoneId, @NotBlank String targetZoneId,
                                @Min(1) Integer vehiclesToMove, String reason) { }

    public record AssignRequest(@NotBlank String assignee) { }

    public record CompleteRequest(List<UUID> vehicleIds) { }

    public record OrderResponse(UUID id, String sourceZoneId, String targetZoneId, int vehiclesToMove,
                                Integer vehiclesMoved, String reason, RelocationOrder.Origin origin,
                                RelocationStatus status, String assignedTo, Instant createdAt, Instant assignedAt,
                                Instant startedAt, Instant completedAt, Long delaySeconds) {
        static OrderResponse from(RelocationOrder o) {
            return new OrderResponse(o.getId(), o.getSourceZoneId(), o.getTargetZoneId(), o.getVehiclesToMove(),
                    o.getVehiclesMoved(), o.getReason(), o.getOrigin(), o.getStatus(), o.getAssignedTo(),
                    o.getCreatedAt(), o.getAssignedAt(), o.getStartedAt(), o.getCompletedAt(), o.delaySeconds());
        }
    }
}
