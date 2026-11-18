package com.urbanmove.history.infrastructure.adapter.in.rest;

import com.urbanmove.history.domain.model.HistoryEntry;
import com.urbanmove.history.domain.model.HistoryEntry.Category;
import com.urbanmove.history.domain.port.in.HistoryUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** API de consulta del historial. */
@RestController
@RequestMapping("/api/v1/history")
@Tag(name = "History", description = "Histórico de reservas, viajes, incidencias, mantenimiento y operaciones")
public class HistoryController {

    private final HistoryUseCase useCase;

    public HistoryController(HistoryUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping("/users/{userId}")
    @Operation(summary = "Historial personal (category=RESERVATION o RIDE para reservas y viajes)")
    public List<HistoryEntry> byUser(@PathVariable String userId, @RequestParam(required = false) Category category,
                                     @RequestParam(defaultValue = "100") int limit) {
        return useCase.byUser(userId, category, limit);
    }

    @GetMapping("/vehicles/{vehicleId}")
    @Operation(summary = "Historial de un recurso (viajes, mantenimiento, incidencias...)")
    public List<HistoryEntry> byVehicle(@PathVariable String vehicleId,
                                        @RequestParam(required = false) Category category,
                                        @RequestParam(defaultValue = "100") int limit) {
        return useCase.byVehicle(vehicleId, category, limit);
    }

    @GetMapping("/correlations/{correlationId}")
    @Operation(summary = "Todos los eventos de un mismo flujo (diagnóstico extremo a extremo)")
    public List<HistoryEntry> byCorrelation(@PathVariable String correlationId) {
        return useCase.byCorrelation(correlationId);
    }

    @GetMapping("/events")
    @Operation(summary = "Últimos eventos registrados (filtrables por categoría y tipo)")
    public List<HistoryEntry> recent(@RequestParam(required = false) Category category,
                                     @RequestParam(required = false) String eventType,
                                     @RequestParam(defaultValue = "50") int limit) {
        return useCase.recent(category, eventType, limit);
    }
}
