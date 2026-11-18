package com.urbanmove.history.domain.model;

import java.time.Instant;

/**
 * Una entrada del historial: un evento de dominio tal como ocurrió, indexado por usuario, recurso, zona,
 * entidad de referencia (reserva, viaje, orden...) y correlationId.
 */
public record HistoryEntry(String eventId, String eventType, String source, Category category, String correlationId,
                           Instant occurredAt, String userId, String vehicleId, String zoneId, String referenceId,
                           String payloadJson) {

    /** Categorías que consultan las apps (historial personal de reservas y viajes, historial del recurso...). */
    public enum Category {
        RESERVATION, RIDE, MAINTENANCE, INCIDENT, RELOCATION, FLEET, USER, OTHER;

        public static Category of(String eventType) {
            return switch (eventType) {
                case "VehicleReserved", "ReservationConfirmed", "ReservationCancelled", "ReservationExpired" ->
                        RESERVATION;
                case "RideStarted", "RideFinished" -> RIDE;
                case "IncidentReported" -> INCIDENT;
                case "MaintenanceOrderCreated", "VehicleWithdrawnForMaintenance", "VehicleMaintenanceStatusChanged",
                     "VehicleReturnedToService", "VehicleBatteryLow", "VehicleFaultDetected" -> MAINTENANCE;
                case "DemandHotspotDetected", "RelocationOrderCreated", "RelocationOrderStatusChanged",
                     "RelocationOrderCompleted" -> RELOCATION;
                case "VehiclePurchased", "VehicleRetired" -> FLEET;
                case "UserRegistered" -> USER;
                default -> OTHER;
            };
        }
    }
}
