package com.urbanmove.lambda.maintenance;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MaintenanceDetectionHandlerTest {

    @Test
    void lowBatteryOpensOrder() {
        assertEquals("LOW_BATTERY", MaintenanceDetectionHandler.detectReason(15, 3, false));
    }

    @Test
    void faultHasPriorityOverBattery() {
        assertEquals("FAULT_DETECTED", MaintenanceDetectionHandler.detectReason(10, 3, true));
    }

    @Test
    void tooManyUsesOpensOrder() {
        assertEquals("MAINTENANCE_DUE", MaintenanceDetectionHandler.detectReason(80, 50, false));
    }

    @Test
    void healthyVehicleNeedsNothing() {
        assertNull(MaintenanceDetectionHandler.detectReason(80, 10, false));
    }
}
