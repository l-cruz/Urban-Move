package com.urbanmove.telemetry.domain.model;

/** Umbrales de mantenimiento (configurables; por defecto los mismos que la Lambda maintenance-detection). */
public record TelemetryRules(int lowBatteryThreshold, int maxUsesSinceReview) { }
