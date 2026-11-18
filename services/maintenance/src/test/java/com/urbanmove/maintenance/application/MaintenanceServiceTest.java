package com.urbanmove.maintenance.application;

import com.urbanmove.common.error.DependencyUnavailableException;
import com.urbanmove.maintenance.application.usecase.MaintenanceService;
import com.urbanmove.maintenance.domain.model.Incident;
import com.urbanmove.maintenance.domain.model.MaintenanceOrder;
import com.urbanmove.maintenance.domain.model.OrderSource;
import com.urbanmove.maintenance.domain.model.OrderType;
import com.urbanmove.maintenance.domain.model.VehicleInfo;
import com.urbanmove.maintenance.domain.port.in.MaintenanceUseCase.RequestResult;
import com.urbanmove.maintenance.domain.port.out.IncidentRepository;
import com.urbanmove.maintenance.domain.port.out.MaintenanceEventPublisher;
import com.urbanmove.maintenance.domain.port.out.MaintenanceOrderRepository;
import com.urbanmove.maintenance.domain.port.out.VehicleDirectory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MaintenanceServiceTest {

    private MaintenanceOrderRepository orders;
    private IncidentRepository incidents;
    private MaintenanceEventPublisher events;
    private VehicleDirectory vehicles;
    private MaintenanceService service;
    private final UUID vehicle = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        orders = Mockito.mock(MaintenanceOrderRepository.class);
        incidents = Mockito.mock(IncidentRepository.class);
        events = Mockito.mock(MaintenanceEventPublisher.class);
        vehicles = Mockito.mock(VehicleDirectory.class);
        service = new MaintenanceService(orders, incidents, events, vehicles);
        when(orders.save(any(MaintenanceOrder.class))).thenAnswer(inv -> inv.getArgument(0));
        when(incidents.save(any(Incident.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orders.findOpenByVehicleId(vehicle)).thenReturn(Optional.empty());
    }

    @Test
    void systemRequestIsIdempotentPerVehicle() {
        MaintenanceOrder existing = MaintenanceOrder.open(vehicle, "BIKE", "ZONE-1", OrderType.RECHARGE,
                "LOW_BATTERY", OrderSource.SYSTEM);
        when(orders.findOpenByVehicleId(vehicle)).thenReturn(Optional.of(existing));

        RequestResult result = service.requestOrder(vehicle, "LOW_BATTERY");

        assertFalse(result.created());
        assertEquals(existing.getId(), result.order().getId());
        verify(orders, never()).save(any());
        verify(events, never()).orderCreated(any());
    }

    @Test
    void orderIsCreatedEvenIfAvailabilityIsDown() {
        when(vehicles.find(vehicle)).thenThrow(new DependencyUnavailableException("availability", null));

        RequestResult result = service.requestOrder(vehicle, "LOW_BATTERY");

        assertTrue(result.created());
        assertEquals(OrderType.RECHARGE, result.order().getType());
        assertEquals(VehicleInfo.UNKNOWN, result.order().getZoneId());
        verify(events).orderCreated(result.order());
    }

    @Test
    void cannotWithdrawAVehicleThatIsInUse() {
        MaintenanceOrder order = MaintenanceOrder.open(vehicle, "BIKE", "ZONE-1", OrderType.REPAIR, "FAULT",
                OrderSource.STAFF);
        when(orders.findById(order.getId())).thenReturn(Optional.of(order));
        when(vehicles.find(vehicle)).thenReturn(Optional.of(new VehicleInfo("BIKE", "ZONE-1", "IN_USE")));

        assertThrows(IllegalStateException.class, () -> service.withdraw(order.getId()));
        verify(events, never()).vehicleWithdrawn(any());
    }

    @Test
    void faultIncidentOpensARepairOrderAndIsLinkedToIt() {
        when(vehicles.find(vehicle)).thenReturn(Optional.of(new VehicleInfo("SCOOTER", "ZONE-2", "AVAILABLE")));

        Incident incident = service.reportIncident(vehicle, Incident.IncidentType.VANDALISM, "Rueda pinchada",
                "user-1", "USER");

        assertNotNull(incident.maintenanceOrderId());
        verify(events).incidentReported(incident);
    }
}
