package com.urbanmove.inventory.infrastructure.adapter.in.rest;

import com.urbanmove.inventory.domain.model.AdminStatus;
import com.urbanmove.inventory.domain.model.Vehicle;
import com.urbanmove.inventory.domain.model.VehicleType;
import com.urbanmove.inventory.domain.port.in.InventoryUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** API de inventario y adquisiciones (la usa la app de mantenimiento y operaciones). */
@RestController
@RequestMapping("/api/v1/inventory/vehicles")
@Tag(name = "Inventory", description = "Activos de la flota y adquisiciones")
public class InventoryController {

    private final InventoryUseCase useCase;

    public InventoryController(InventoryUseCase useCase) {
        this.useCase = useCase;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar la compra o incorporación de recursos (quantity > 1 = lote)")
    public List<VehicleResponse> purchase(@Valid @RequestBody PurchaseRequest r) {
        return useCase.purchase(new InventoryUseCase.PurchaseCommand(r.vehicleType(), r.model(), r.purchaseDate(),
                        r.purchasePrice(), r.supplier(), r.zoneId(), r.quantity() == null ? 1 : r.quantity()))
                .stream().map(VehicleResponse::from).toList();
    }

    @GetMapping
    @Operation(summary = "Listar activos por tipo y estado administrativo")
    public List<VehicleResponse> list(@RequestParam(required = false) VehicleType vehicleType,
                                      @RequestParam(required = false) AdminStatus status) {
        return useCase.list(vehicleType, status).stream().map(VehicleResponse::from).toList();
    }

    @GetMapping("/{vehicleId}")
    @Operation(summary = "Ficha de un activo")
    public VehicleResponse get(@PathVariable UUID vehicleId) {
        return VehicleResponse.from(useCase.get(vehicleId));
    }

    @PostMapping("/{vehicleId}/retire")
    @Operation(summary = "Dar de baja definitivamente un recurso (no si está en un viaje)")
    public VehicleResponse retire(@PathVariable UUID vehicleId, @Valid @RequestBody RetireRequest request) {
        return VehicleResponse.from(useCase.retire(vehicleId, request.reason()));
    }

    public record PurchaseRequest(@NotNull VehicleType vehicleType, @NotBlank String model, LocalDate purchaseDate,
                                  BigDecimal purchasePrice, String supplier, @NotBlank String zoneId,
                                  @Min(1) @Max(50) Integer quantity) { }

    public record RetireRequest(@NotBlank String reason) { }

    public record VehicleResponse(UUID id, VehicleType vehicleType, String model, LocalDate purchaseDate,
                                  BigDecimal purchasePrice, String supplier, String homeZoneId,
                                  AdminStatus adminStatus, Instant createdAt, Instant retiredAt,
                                  String retirementReason) {
        static VehicleResponse from(Vehicle v) {
            return new VehicleResponse(v.getId(), v.getType(), v.getModel(), v.getPurchaseDate(),
                    v.getPurchasePrice(), v.getSupplier(), v.getHomeZoneId(), v.getAdminStatus(), v.getCreatedAt(),
                    v.getRetiredAt(), v.getRetirementReason());
        }
    }
}
