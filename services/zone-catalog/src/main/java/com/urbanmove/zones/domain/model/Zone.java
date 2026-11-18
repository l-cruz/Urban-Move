package com.urbanmove.zones.domain.model;

/**
 * Zona de operación de la ciudad (metadatos geográficos simplificados: centro y radio).
 *
 * @param id             código estable, p. ej. ZONE-1 (lo usan reservas, viajes y los data marts)
 * @param parkingAllowed si se puede finalizar un viaje y dejar el recurso aquí
 * @param maxCapacity    recursos que caben (referencia para detectar exceso)
 * @param restrictions   texto libre con restricciones (horarios, zonas peatonales...)
 */
public record Zone(String id, String name, String district, double latitude, double longitude, int radiusMeters,
                   boolean parkingAllowed, int maxCapacity, String restrictions, boolean active) {

    public Zone {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("La zona necesita un código");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("La zona necesita un nombre");
        }
        if (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
            throw new IllegalArgumentException("Coordenadas fuera de rango");
        }
        if (radiusMeters <= 0 || maxCapacity < 0) {
            throw new IllegalArgumentException("Radio y capacidad deben ser positivos");
        }
    }

    /** Regla de aparcamiento: la zona debe estar activa y permitirlo. */
    public ParkingDecision parkingDecision() {
        if (!active) {
            return new ParkingDecision(id, false, "Zona fuera de servicio");
        }
        if (!parkingAllowed) {
            return new ParkingDecision(id, false,
                    restrictions == null || restrictions.isBlank() ? "No se permite aparcar" : restrictions);
        }
        return new ParkingDecision(id, true, null);
    }

    public record ParkingDecision(String zoneId, boolean allowed, String reason) { }
}
