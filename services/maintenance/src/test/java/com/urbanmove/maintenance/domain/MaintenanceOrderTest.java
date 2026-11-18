package com.urbanmove.maintenance.domain;

import com.urbanmove.maintenance.domain.model.MaintenanceOrder;
import com.urbanmove.maintenance.domain.model.OrderSource;
import com.urbanmove.maintenance.domain.model.OrderStatus;
import com.urbanmove.maintenance.domain.model.OrderType;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MaintenanceOrderTest {

    private MaintenanceOrder newOrder(OrderType type) {
        return MaintenanceOrder.open(UUID.randomUUID(), "UNKNOWN", "UNKNOWN", type, "LOW_BATTERY",
                OrderSource.SYSTEM);
    }

    @Test
    void fullRechargeFlowAndRealLocationFilledOnWithdrawal() {
        MaintenanceOrder o = newOrder(OrderType.RECHARGE);

        o.withdraw("SCOOTER", "ZONE-3");
        assertEquals("ZONE-3", o.getZoneId());
        assertEquals("SCOOTER", o.getVehicleType());
        assertEquals("CHARGING", o.startTask());
        o.completeTask("Batería al 100 %");
        o.returnToService("ZONE-1");

        assertEquals(OrderStatus.COMPLETED, o.getStatus());
        assertEquals("ZONE-1", o.getZoneId());
    }

    @Test
    void repairPutsTheVehicleInRepairing() {
        MaintenanceOrder o = newOrder(OrderType.REPAIR);
        o.withdraw(null, null);
        assertEquals("REPAIRING", o.startTask());
    }

    @Test
    void cannotSkipSteps() {
        MaintenanceOrder o = newOrder(OrderType.REVIEW);
        assertThrows(IllegalStateException.class, o::startTask);
        assertThrows(IllegalStateException.class, () -> o.returnToService(null));
    }

    @Test
    void cannotCancelAfterWithdrawal() {
        MaintenanceOrder o = newOrder(OrderType.REVIEW);
        o.withdraw(null, null);
        assertThrows(IllegalStateException.class, o::cancel);
    }

    @Test
    void reasonsMapToTaskTypes() {
        assertEquals(OrderType.RECHARGE, OrderType.fromReason("LOW_BATTERY"));
        assertEquals(OrderType.REPAIR, OrderType.fromReason("FAULT_DETECTED"));
        assertEquals(OrderType.REVIEW, OrderType.fromReason("MAINTENANCE_DUE"));
    }
}
