package com.urbanmove.rides.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Tarifa simulada: desbloqueo + precio por minuto iniciado según el tipo de recurso.
 * Es un coste preliminar (la facturación real queda fuera del alcance del proyecto).
 */
public final class Tariff {

    static final BigDecimal UNLOCK_FEE = new BigDecimal("1.00");
    static final BigDecimal BIKE_PER_MINUTE = new BigDecimal("0.10");
    static final BigDecimal SCOOTER_PER_MINUTE = new BigDecimal("0.20");
    static final BigDecimal DEFAULT_PER_MINUTE = new BigDecimal("0.15");

    private Tariff() { }

    public static BigDecimal cost(String vehicleType, long durationSeconds) {
        long minutes = Math.max(1, (durationSeconds + 59) / 60);
        return UNLOCK_FEE.add(perMinute(vehicleType).multiply(BigDecimal.valueOf(minutes)))
                .setScale(2, RoundingMode.HALF_UP);
    }

    static BigDecimal perMinute(String vehicleType) {
        if ("BIKE".equalsIgnoreCase(vehicleType)) {
            return BIKE_PER_MINUTE;
        }
        if ("SCOOTER".equalsIgnoreCase(vehicleType)) {
            return SCOOTER_PER_MINUTE;
        }
        return DEFAULT_PER_MINUTE;
    }
}
