package com.urbanmove.availability.infrastructure.adapter.in.rest;

import com.urbanmove.availability.domain.model.StateCount;
import com.urbanmove.availability.domain.model.VehicleAvailability;
import com.urbanmove.availability.domain.model.VehicleState;
import com.urbanmove.availability.domain.port.in.AvailabilityUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** API de solo lectura: qué recursos pueden reservarse ahora y en qué estado está la flota. */
@RestController
@RequestMapping("/api/v1/availability")
@Tag(name = "Availability", description = "Estado operativo de bicicletas y patinetes")
public class AvailabilityController {

    private final AvailabilityUseCase useCase;

    public AvailabilityController(AvailabilityUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping("/vehicles")
    @Operation(summary = "Buscar recursos por zona, tipo (BIKE/SCOOTER) y estado (p. ej. AVAILABLE)")
    public List<VehicleResponse> search(@RequestParam(required = false) String zoneId,
                                        @RequestParam(required = false) String vehicleType,
                                        @RequestParam(required = false) VehicleState state) {
        return useCase.search(zoneId, vehicleType, state).stream().map(VehicleResponse::from).toList();
    }

    @GetMapping("/vehicles/{vehicleId}")
    @Operation(summary = "Estado actual de un recurso")
    public VehicleResponse get(@PathVariable UUID vehicleId) {
        return VehicleResponse.from(useCase.get(vehicleId));
    }

    @GetMapping("/summary")
    @Operation(summary = "Recursos por estado y por zona/tipo/estado")
    public SummaryResponse summary() {
        List<StateCount> rows = useCase.summary();
        Map<VehicleState, Long> byState = new EnumMap<>(VehicleState.class);
        for (VehicleState s : VehicleState.values()) {
            byState.put(s, 0L);
        }
        rows.forEach(r -> byState.merge(r.state(), r.vehicles(), Long::sum));
        long total = rows.stream().mapToLong(StateCount::vehicles).sum();
        return new SummaryResponse(total, byState, rows);
    }

    public record VehicleResponse(UUID vehicleId, String vehicleType, String zoneId, VehicleState state,
                                  UUID reservedBy, UUID reservationId, Instant updatedAt) {
        static VehicleResponse from(VehicleAvailability v) {
            return new VehicleResponse(v.getVehicleId(), v.getVehicleType(), v.getZoneId(), v.getState(),
                    v.getReservedBy(), v.getReservationId(), v.getUpdatedAt());
        }
    }

    public record SummaryResponse(long total, Map<VehicleState, Long> byState, List<StateCount> byZone) { }
}
