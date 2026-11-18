package com.urbanmove.inventory.application;

import com.urbanmove.inventory.application.usecase.InventoryService;
import com.urbanmove.inventory.domain.model.AdminStatus;
import com.urbanmove.inventory.domain.model.Vehicle;
import com.urbanmove.inventory.domain.model.VehicleType;
import com.urbanmove.inventory.domain.port.in.InventoryUseCase.PurchaseCommand;
import com.urbanmove.inventory.domain.port.out.InventoryEventPublisher;
import com.urbanmove.inventory.domain.port.out.OperationalStateQuery;
import com.urbanmove.inventory.domain.port.out.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InventoryServiceTest {

    private VehicleRepository repository;
    private InventoryEventPublisher events;
    private OperationalStateQuery state;
    private InventoryService service;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(VehicleRepository.class);
        events = Mockito.mock(InventoryEventPublisher.class);
        state = Mockito.mock(OperationalStateQuery.class);
        service = new InventoryService(repository, events, state);
        when(repository.save(any(Vehicle.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private PurchaseCommand command(int quantity) {
        return new PurchaseCommand(VehicleType.SCOOTER, "Xiaomi 4 Pro", null, new BigDecimal("599.00"), "Proveedor",
                "ZONE-1", quantity);
    }

    @Test
    void batchPurchasePublishesOneEventPerVehicle() {
        List<Vehicle> vehicles = service.purchase(command(3));

        assertEquals(3, vehicles.size());
        verify(events, times(3)).vehiclePurchased(any());
    }

    @Test
    void rejectsInvalidQuantities() {
        assertThrows(IllegalArgumentException.class, () -> service.purchase(command(0)));
        assertThrows(IllegalArgumentException.class, () -> service.purchase(command(51)));
    }

    @Test
    void cannotRetireAVehicleInUse() {
        Vehicle v = Vehicle.acquire(VehicleType.BIKE, "Urbana", null, null, null, "ZONE-1");
        when(repository.findById(v.getId())).thenReturn(Optional.of(v));
        when(state.stateOf(v.getId())).thenReturn(Optional.of("IN_USE"));

        assertThrows(IllegalStateException.class, () -> service.retire(v.getId(), "Siniestro"));
        verify(events, never()).vehicleRetired(any());
    }

    @Test
    void retiresAVehicleThatIsNotInUse() {
        Vehicle v = Vehicle.acquire(VehicleType.BIKE, "Urbana", null, null, null, "ZONE-1");
        when(repository.findById(v.getId())).thenReturn(Optional.of(v));
        when(state.stateOf(v.getId())).thenReturn(Optional.of("WITHDRAWN"));

        assertEquals(AdminStatus.RETIRED, service.retire(v.getId(), "Fin de vida útil").getAdminStatus());
        verify(events).vehicleRetired(v);
    }
}
