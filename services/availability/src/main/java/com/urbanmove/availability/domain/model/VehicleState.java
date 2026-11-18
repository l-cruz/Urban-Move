package com.urbanmove.availability.domain.model;

/** Ciclo de vida operativo de un recurso (enunciado, sección 5; detalle en docs/state-machine.md). */
public enum VehicleState {
    /** Disponible para reserva o uso. */
    AVAILABLE,
    /** Reservado temporalmente por un usuario. */
    RESERVED,
    /** En uso durante un viaje. */
    IN_USE,
    /** Batería baja: solo para mantenimiento o pendiente de retirada. */
    LOW_BATTERY,
    /** Retirado de la vía pública. */
    WITHDRAWN,
    /** En proceso de recarga. */
    CHARGING,
    /** En reparación o revisión. */
    REPAIRING,
    /** Listo para volver a la calle. */
    READY_FOR_SERVICE,
    /** Dado de baja definitivamente. */
    RETIRED
}
