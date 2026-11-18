package com.urbanmove.telemetry.domain;

import com.urbanmove.telemetry.domain.model.Reading;
import com.urbanmove.telemetry.domain.model.TelemetryRules;
import com.urbanmove.telemetry.domain.model.VehicleTelemetry;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VehicleTelemetryTest {

    private final TelemetryRules rules = new TelemetryRules(20, 50);

    private static Reading battery(int level) {
        return new Reading(level, null, null, null, null, null);
    }

    @Test
    void lowBatteryIsNotifiedOnlyOnceUntilItRecovers() {
        VehicleTelemetry t = VehicleTelemetry.register(UUID.randomUUID(), "SCOOTER", "ZONE-1");

        assertTrue(t.applyReading(battery(15), rules).batteryBecameLow());
        assertFalse(t.applyReading(battery(12), rules).batteryBecameLow());
        assertFalse(t.applyReading(battery(80), rules).batteryBecameLow());
        assertTrue(t.applyReading(battery(10), rules).batteryBecameLow());
    }

    @Test
    void faultIsDetectedOnTransitionAndRequiresMaintenance() {
        VehicleTelemetry t = VehicleTelemetry.register(UUID.randomUUID(), "BIKE", "ZONE-1");
        VehicleTelemetry.ReadingOutcome outcome = t.applyReading(new Reading(90, null, null, null, 1.5, true), rules);

        assertTrue(outcome.faultDetected());
        assertTrue(outcome.needsMaintenance());
        assertEquals(1.5, t.getKmTotal());
    }

    @Test
    void ridesCountAsUsesAndReviewResetsThem() {
        VehicleTelemetry t = VehicleTelemetry.register(UUID.randomUUID(), "BIKE", "ZONE-1");
        for (int i = 0; i < 50; i++) {
            t.rideFinished("ZONE-2");
        }
        assertTrue(t.needsMaintenance(rules));
        assertEquals("ZONE-2", t.getZoneId());

        t.returnedToService("REVIEW");
        assertEquals(0, t.getUsesSinceReview());
        assertFalse(t.needsMaintenance(rules));
    }

    @Test
    void rechargeRestoresBattery() {
        VehicleTelemetry t = VehicleTelemetry.register(UUID.randomUUID(), "SCOOTER", "ZONE-1");
        t.applyReading(battery(5), rules);
        t.returnedToService("RECHARGE");
        assertEquals(100, t.getBatteryLevel());
    }

    @Test
    void invalidReadingsAreRejected() {
        VehicleTelemetry t = VehicleTelemetry.register(UUID.randomUUID(), "SCOOTER", "ZONE-1");
        assertThrows(IllegalArgumentException.class, () -> t.applyReading(battery(101), rules));
        assertThrows(IllegalArgumentException.class, () -> t.applyReading(new Reading(null, null, null, null,
                null, null), rules));
    }
}
