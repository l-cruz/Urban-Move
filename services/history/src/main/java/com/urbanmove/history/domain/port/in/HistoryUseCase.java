package com.urbanmove.history.domain.port.in;

import com.urbanmove.history.domain.model.HistoryEntry;
import com.urbanmove.history.domain.model.HistoryEntry.Category;

import java.util.List;

/** Puerto de entrada del historial. */
public interface HistoryUseCase {

    /** Registra un evento. Idempotente: el mismo eventId solo se guarda una vez. */
    void record(HistoryEntry entry);

    List<HistoryEntry> byUser(String userId, Category category, int limit);

    List<HistoryEntry> byVehicle(String vehicleId, Category category, int limit);

    /** Todo lo ocurrido en un flujo (petición → eventos → consumidores): diagnóstico extremo a extremo. */
    List<HistoryEntry> byCorrelation(String correlationId);

    List<HistoryEntry> recent(Category category, String eventType, int limit);
}
