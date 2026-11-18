package com.urbanmove.availability.domain.model;

/** Recursos agrupados por zona, tipo y estado (para el dashboard y la app de mantenimiento). */
public record StateCount(String zoneId, String vehicleType, VehicleState state, long vehicles) { }
