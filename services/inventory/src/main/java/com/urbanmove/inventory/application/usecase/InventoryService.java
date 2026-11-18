package com.urbanmove.inventory.application.usecase;

import com.urbanmove.inventory.domain.model.AdminStatus;
import com.urbanmove.inventory.domain.model.Vehicle;
import com.urbanmove.inventory.domain.model.VehicleType;
import com.urbanmove.inventory.domain.port.in.InventoryUseCase;
import com.urbanmove.inventory.domain.port.out.InventoryEventPublisher;
import com.urbanmove.inventory.domain.port.out.OperationalStateQuery;
import com.urbanmove.inventory.domain.port.out.VehicleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

/** Casos de uso de inventario y adquisiciones. */
@Service
@Transactional
public class InventoryService implements InventoryUseCase {

    static final int MAX_BATCH = 50;

    private final VehicleRepository repository;
    private final InventoryEventPublisher events;
    private final OperationalStateQuery operationalState;

    public InventoryService(VehicleRepository repository, InventoryEventPublisher events,
                            OperationalStateQuery operationalState) {
        this.repository = repository;
        this.events = events;
        this.operationalState = operationalState;
    }

    @Override
    public List<Vehicle> purchase(PurchaseCommand c) {
        if (c.quantity() < 1 || c.quantity() > MAX_BATCH) {
            throw new IllegalArgumentException("La cantidad debe estar entre 1 y " + MAX_BATCH);
        }
        List<Vehicle> created = new ArrayList<>();
        for (int i = 0; i < c.quantity(); i++) {
            Vehicle saved = repository.save(Vehicle.acquire(c.type(), c.model(), c.purchaseDate(),
                    c.purchasePrice(), c.supplier(), c.zoneId()));
            events.vehiclePurchased(saved);
            created.add(saved);
        }
        return created;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Vehicle> list(VehicleType type, AdminStatus status) {
        return repository.findAll().stream()
                .filter(v -> type == null || v.getType() == type)
                .filter(v -> status == null || v.getAdminStatus() == status)
                .sorted(Comparator.comparing(Vehicle::getCreatedAt).reversed())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Vehicle get(UUID vehicleId) {
        return repository.findById(vehicleId)
                .orElseThrow(() -> new NoSuchElementException("Recurso no encontrado: " + vehicleId));
    }

    @Override
    public Vehicle retire(UUID vehicleId, String reason) {
        Vehicle vehicle = get(vehicleId);
        operationalState.stateOf(vehicleId).ifPresent(state -> {
            if ("IN_USE".equals(state)) {
                throw new IllegalStateException("No se puede dar de baja un recurso que está en un viaje");
            }
        });
        vehicle.retire(reason);
        Vehicle saved = repository.save(vehicle);
        events.vehicleRetired(saved);
        return saved;
    }
}
