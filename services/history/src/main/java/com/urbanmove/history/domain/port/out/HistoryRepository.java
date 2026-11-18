package com.urbanmove.history.domain.port.out;

import com.urbanmove.history.domain.model.HistoryEntry;
import com.urbanmove.history.domain.model.HistoryEntry.Category;

import java.util.List;

/** Puerto de salida: almacén del historial (base de datos propia "history"). */
public interface HistoryRepository {

    void insertIfAbsent(HistoryEntry entry);

    List<HistoryEntry> find(String column, String value, Category category, int limit);

    List<HistoryEntry> recent(Category category, String eventType, int limit);
}
