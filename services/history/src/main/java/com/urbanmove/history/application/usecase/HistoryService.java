package com.urbanmove.history.application.usecase;

import com.urbanmove.history.domain.model.HistoryEntry;
import com.urbanmove.history.domain.model.HistoryEntry.Category;
import com.urbanmove.history.domain.port.in.HistoryUseCase;
import com.urbanmove.history.domain.port.out.HistoryRepository;
import org.springframework.stereotype.Service;

import java.util.List;

/** Casos de uso del historial. Las búsquedas se limitan a 500 filas para no bloquear la base de datos. */
@Service
public class HistoryService implements HistoryUseCase {

    static final int MAX_LIMIT = 500;

    private final HistoryRepository repository;

    public HistoryService(HistoryRepository repository) {
        this.repository = repository;
    }

    @Override
    public void record(HistoryEntry entry) {
        repository.insertIfAbsent(entry);
    }

    @Override
    public List<HistoryEntry> byUser(String userId, Category category, int limit) {
        return repository.find("user_id", userId, category, clamp(limit));
    }

    @Override
    public List<HistoryEntry> byVehicle(String vehicleId, Category category, int limit) {
        return repository.find("vehicle_id", vehicleId, category, clamp(limit));
    }

    @Override
    public List<HistoryEntry> byCorrelation(String correlationId) {
        return repository.find("correlation_id", correlationId, null, MAX_LIMIT);
    }

    @Override
    public List<HistoryEntry> recent(Category category, String eventType, int limit) {
        return repository.recent(category, eventType, clamp(limit));
    }

    private static int clamp(int limit) {
        return Math.max(1, Math.min(limit, MAX_LIMIT));
    }
}
