package com.urbanmove.maintenance.domain.model;

/** Quién originó la orden. */
public enum OrderSource {
    /** Detección automática (Lambda maintenance-detection o evento de telemetría). */
    SYSTEM,
    /** Personal de mantenimiento desde la app. */
    STAFF,
    /** Incidencia reportada por un usuario o por mantenimiento. */
    INCIDENT
}
