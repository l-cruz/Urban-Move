package com.urbanmove.zones.infrastructure.adapter.in.rest;

import com.urbanmove.zones.domain.model.Zone;
import com.urbanmove.zones.domain.port.in.ZoneUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** API del catálogo de zonas. */
@RestController
@RequestMapping("/api/v1/zones")
@Tag(name = "Zones", description = "Zonas de operación y restricciones de aparcamiento")
public class ZoneController {

    private final ZoneUseCase useCase;

    public ZoneController(ZoneUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    @Operation(summary = "Listar zonas (por defecto solo las activas)")
    public List<Zone> list(@RequestParam(defaultValue = "false") boolean includeInactive) {
        return useCase.list(includeInactive);
    }

    @GetMapping("/{zoneId}")
    @Operation(summary = "Detalle de una zona")
    public Zone get(@PathVariable String zoneId) {
        return useCase.get(zoneId);
    }

    @GetMapping("/{zoneId}/parking")
    @Operation(summary = "¿Se puede dejar un recurso en esta zona? (lo usa rides al finalizar un viaje)")
    public Zone.ParkingDecision parking(@PathVariable String zoneId) {
        return useCase.checkParking(zoneId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear una zona (operaciones)")
    public Zone create(@RequestBody Zone zone) {
        return useCase.create(zone);
    }

    @PutMapping("/{zoneId}")
    @Operation(summary = "Actualizar una zona (restricciones, capacidad, activar/desactivar)")
    public Zone update(@PathVariable String zoneId, @RequestBody Zone zone) {
        return useCase.update(zoneId, zone);
    }
}
