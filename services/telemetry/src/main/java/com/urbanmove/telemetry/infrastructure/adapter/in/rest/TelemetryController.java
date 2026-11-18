package com.urbanmove.telemetry.infrastructure.adapter.in.rest;

import com.urbanmove.telemetry.domain.model.Reading;
import com.urbanmove.telemetry.domain.model.ReadingRecord;
import com.urbanmove.telemetry.domain.model.VehicleTelemetry;
import com.urbanmove.telemetry.domain.port.in.TelemetryUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** API de telemetría: los recursos (o el simulador) envían lecturas; mantenimiento consulta alertas. */
@RestController
@RequestMapping("/api/v1/telemetry")
@Tag(name = "Telemetry", description = "Batería, ubicación, kilómetros y usos")
public class TelemetryController {

    private final TelemetryUseCase useCase;

    public TelemetryController(TelemetryUseCase useCase) {
        this.useCase = useCase;
    }

    @PostMapping("/vehicles/{vehicleId}/readings")
    @Operation(summary = "Registrar una lectura (batteryLevel obligatorio; el resto opcional)")
    public TelemetryResponse record(@PathVariable UUID vehicleId, @RequestBody Reading reading) {
        return TelemetryResponse.from(useCase.recordReading(vehicleId, reading));
    }

    @GetMapping("/vehicles/{vehicleId}")
    @Operation(summary = "Último estado de telemetría de un recurso")
    public TelemetryResponse get(@PathVariable UUID vehicleId) {
        return TelemetryResponse.from(useCase.get(vehicleId));
    }

    @GetMapping("/vehicles/{vehicleId}/readings")
    @Operation(summary = "Últimas lecturas de un recurso")
    public List<ReadingRecord> readings(@PathVariable UUID vehicleId, @RequestParam(defaultValue = "20") int limit) {
        return useCase.recentReadings(vehicleId, limit);
    }

    @GetMapping("/alerts")
    @Operation(summary = "Recursos con batería baja, avería o demasiados usos desde la última revisión")
    public List<TelemetryResponse> alerts() {
        return useCase.alerts().stream().map(TelemetryResponse::from).toList();
    }

    public record TelemetryResponse(UUID vehicleId, String vehicleType, String zoneId, int batteryLevel,
                                    Double latitude, Double longitude, double kmTotal, int usesSinceReview,
                                    boolean hasFault, Instant lastReadingAt) {
        static TelemetryResponse from(VehicleTelemetry t) {
            return new TelemetryResponse(t.getVehicleId(), t.getVehicleType(), t.getZoneId(), t.getBatteryLevel(),
                    t.getLatitude(), t.getLongitude(), t.getKmTotal(), t.getUsesSinceReview(), t.isHasFault(),
                    t.getLastReadingAt());
        }
    }
}
