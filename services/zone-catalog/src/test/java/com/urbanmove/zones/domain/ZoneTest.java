package com.urbanmove.zones.domain;

import com.urbanmove.zones.domain.model.Zone;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ZoneTest {

    private Zone zone(boolean parking, boolean active) {
        return new Zone("ZONE-X", "Prueba", "Centro", 28.1, -15.4, 300, parking, 10, null, active);
    }

    @Test
    void parkingIsAllowedOnlyInActiveZonesThatAllowIt() {
        assertTrue(zone(true, true).parkingDecision().allowed());
        assertFalse(zone(false, true).parkingDecision().allowed());
        assertFalse(zone(true, false).parkingDecision().allowed());
    }

    @Test
    void invalidZonesAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> new Zone(" ", "x", null, 0, 0, 100, true, 1, null, true));
        assertThrows(IllegalArgumentException.class,
                () -> new Zone("Z", "x", null, 100, 0, 100, true, 1, null, true));
        assertThrows(IllegalArgumentException.class,
                () -> new Zone("Z", "x", null, 0, 0, 0, true, 1, null, true));
    }
}
