package com.urbanmove.maintenance.infrastructure.adapter.in.rest;

import com.urbanmove.maintenance.domain.model.Incident;
import com.urbanmove.maintenance.domain.model.MaintenanceOrder;
import com.urbanmove.maintenance.domain.model.OrderSource;
import com.urbanmove.maintenance.domain.model.OrderStatus;
import com.urbanmove.maintenance.domain.model.OrderType;
import com.urbanmove.maintenance.domain.port.in.MaintenanceUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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

/** API de la app de mantenimiento: órdenes (retirar, recargar/reparar, devolver al servicio) e incidencias. */
@RestController
@RequestMapping("/api/v1/maintenance")
@Tag(name = "Maintenance", description = "Órdenes de mantenimiento e incidencias")
public class MaintenanceController {

    private final MaintenanceUseCase useCase;

    public MaintenanceController(MaintenanceUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping("/orders")
    @Operation(summary = "Listar órdenes por estado y/o recurso")
    public List<OrderResponse> list(@RequestParam(required = false) OrderStatus status,
                                    @RequestParam(required = false) UUID vehicleId) {
        return useCase.list(status, vehicleId).stream().map(OrderResponse::from).toList();
    }

    @GetMapping("/orders/stats")
    @Operation(summary = "Número de órdenes por estado (dashboard)")
    public Map<OrderStatus, Long> stats() {
        return useCase.stats();
    }

    @GetMapping("/orders/{orderId}")
    @Operation(summary = "Detalle de una orden")
    public OrderResponse get(@PathVariable UUID orderId) {
        return OrderResponse.from(useCase.get(orderId));
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear una orden a mano (recarga, reparación o revisión)")
    public OrderResponse create(@Valid @RequestBody CreateOrderRequest r) {
        return OrderResponse.from(useCase.createOrder(r.vehicleId(), r.type(), r.reason(), r.assignedTo()));
    }

    @PostMapping("/orders/{orderId}/assign")
    @Operation(summary = "Asignar la orden a una persona del equipo")
    public OrderResponse assign(@PathVariable UUID orderId, @Valid @RequestBody AssignRequest r) {
        return OrderResponse.from(useCase.assign(orderId, r.assignee()));
    }

    @PostMapping("/orders/{orderId}/withdraw")
    @Operation(summary = "Retirar el recurso de la vía pública (deja de ser reservable)")
    public OrderResponse withdraw(@PathVariable UUID orderId) {
        return OrderResponse.from(useCase.withdraw(orderId));
    }

    @PostMapping("/orders/{orderId}/start")
    @Operation(summary = "Registrar el inicio de la recarga, reparación o revisión")
    public OrderResponse start(@PathVariable UUID orderId) {
        return OrderResponse.from(useCase.startTask(orderId));
    }

    @PostMapping("/orders/{orderId}/complete")
    @Operation(summary = "Registrar el fin de la tarea (recurso listo para volver)")
    public OrderResponse complete(@PathVariable UUID orderId, @RequestBody(required = false) NotesRequest r) {
        return OrderResponse.from(useCase.completeTask(orderId, r == null ? null : r.notes()));
    }

    @PostMapping("/orders/{orderId}/return-to-service")
    @Operation(summary = "Volver a poner el recurso en servicio (opcionalmente en otra zona)")
    public OrderResponse returnToService(@PathVariable UUID orderId,
                                         @RequestBody(required = false) ReturnRequest r) {
        return OrderResponse.from(useCase.returnToService(orderId, r == null ? null : r.zoneId()));
    }

    @PostMapping("/orders/{orderId}/cancel")
    @Operation(summary = "Cancelar una orden que aún no ha retirado el recurso")
    public OrderResponse cancel(@PathVariable UUID orderId) {
        return OrderResponse.from(useCase.cancel(orderId));
    }

    @PostMapping("/incidents")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Reportar una incidencia (avería, vandalismo, bloqueo, desaparecido...)")
    public Incident report(@Valid @RequestBody IncidentRequest r) {
        return useCase.reportIncident(r.vehicleId(), r.type(), r.description(), r.reportedBy(),
                r.reporterRole() == null ? "USER" : r.reporterRole());
    }

    @GetMapping("/incidents")
    @Operation(summary = "Listar incidencias (opcionalmente de un recurso)")
    public List<Incident> incidents(@RequestParam(required = false) UUID vehicleId) {
        return useCase.incidents(vehicleId);
    }

    public record CreateOrderRequest(@NotNull UUID vehicleId, @NotNull OrderType type, String reason,
                                     String assignedTo) { }

    public record AssignRequest(@NotBlank String assignee) { }

    public record NotesRequest(String notes) { }

    public record ReturnRequest(String zoneId) { }

    public record IncidentRequest(@NotNull UUID vehicleId, @NotNull Incident.IncidentType type, String description,
                                  String reportedBy, String reporterRole) { }

    public record OrderResponse(UUID id, UUID vehicleId, String vehicleType, String zoneId, OrderType type,
                                String reason, OrderSource source, OrderStatus status, String assignedTo,
                                String notes, Instant createdAt, Instant withdrawnAt, Instant startedAt,
                                Instant readyAt, Instant completedAt) {
        static OrderResponse from(MaintenanceOrder o) {
            return new OrderResponse(o.getId(), o.getVehicleId(), o.getVehicleType(), o.getZoneId(), o.getType(),
                    o.getReason(), o.getSource(), o.getStatus(), o.getAssignedTo(), o.getNotes(), o.getCreatedAt(),
                    o.getWithdrawnAt(), o.getStartedAt(), o.getReadyAt(), o.getCompletedAt());
        }
    }
}
