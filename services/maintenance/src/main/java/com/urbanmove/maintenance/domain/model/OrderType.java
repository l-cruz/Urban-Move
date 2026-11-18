package com.urbanmove.maintenance.domain.model;

/** Tipo de tarea de mantenimiento. */
public enum OrderType {
    RECHARGE,
    REPAIR,
    REVIEW;

    /** Motivos de la Lambda maintenance-detection y de telemetría → tipo de tarea. */
    public static OrderType fromReason(String reason) {
        if ("LOW_BATTERY".equals(reason)) {
            return RECHARGE;
        }
        if ("MAINTENANCE_DUE".equals(reason)) {
            return REVIEW;
        }
        return REPAIR;
    }

    /** Estado operativo del recurso mientras se hace la tarea. */
    public String workingState() {
        return this == RECHARGE ? "CHARGING" : "REPAIRING";
    }
}
