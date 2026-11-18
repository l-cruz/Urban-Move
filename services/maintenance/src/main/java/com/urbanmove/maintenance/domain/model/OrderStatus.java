package com.urbanmove.maintenance.domain.model;

/** Ciclo de vida de una orden de mantenimiento. */
public enum OrderStatus {
    /** Creada (por el sistema o por personal); el recurso sigue en la calle. */
    OPEN,
    /** Recurso retirado de la vía pública. */
    WITHDRAWN,
    /** Recarga, reparación o revisión en curso. */
    IN_PROGRESS,
    /** Tarea terminada; recurso listo para volver a la calle. */
    READY_FOR_SERVICE,
    /** Recurso devuelto al servicio. Estado final. */
    COMPLETED,
    /** Anulada antes de retirar el recurso. Estado final. */
    CANCELLED;

    public boolean isOpen() {
        return this != COMPLETED && this != CANCELLED;
    }
}
