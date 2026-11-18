package com.urbanmove.relocation.domain.model;

/** Ciclo de vida de una orden de recolocación (enunciado 3.2: asignada, en curso o completada). */
public enum RelocationStatus {
    CREATED,
    ASSIGNED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED;

    public boolean isOpen() {
        return this != COMPLETED && this != CANCELLED;
    }
}
