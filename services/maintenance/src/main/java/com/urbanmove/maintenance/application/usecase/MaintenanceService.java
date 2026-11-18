package com.urbanmove.maintenance.application.usecase;

import com.urbanmove.common.error.DependencyUnavailableException;
import com.urbanmove.maintenance.domain.model.Incident;
import com.urbanmove.maintenance.domain.model.MaintenanceOrder;
import com.urbanmove.maintenance.domain.model.OrderSource;
import com.urbanmove.maintenance.domain.model.OrderStatus;
import com.urbanmove.maintenance.domain.model.OrderType;
import com.urbanmove.maintenance.domain.model.VehicleInfo;
import com.urbanmove.maintenance.domain.port.in.MaintenanceUseCase;
import com.urbanmove.maintenance.domain.port.out.IncidentRepository;
import com.urbanmove.maintenance.domain.port.out.MaintenanceEventPublisher;
import com.urbanmove.maintenance.domain.port.out.MaintenanceOrderRepository;
import com.urbanmove.maintenance.domain.port.out.VehicleDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.UUID;

/**
 * Casos de uso de mantenimiento.
 *
 * <p>Tolerancia a fallos: crear una orden pedida por el sistema no depende de que availability responda. Si no
 * responde, la orden se crea con tipo/zona UNKNOWN (se completan al retirar). Retirar el recurso sí exige
 * consultar availability (es quien valida que no está reservado ni en uso): si no responde, 503.
 */
@Service
@Transactional
public class MaintenanceService implements MaintenanceUseCase {

    private static final Logger LOG = LoggerFactory.getLogger(MaintenanceService.class);

    private final MaintenanceOrderRepository orders;
    private final IncidentRepository incidents;
    private final MaintenanceEventPublisher events;
    private final VehicleDirectory vehicles;

    public MaintenanceService(MaintenanceOrderRepository orders, IncidentRepository incidents,
                              MaintenanceEventPublisher events, VehicleDirectory vehicles) {
        this.orders = orders;
        this.incidents = incidents;
        this.events = events;
        this.vehicles = vehicles;
    }

    @Override
    public RequestResult requestOrder(UUID vehicleId, String reason) {
        return openIfAbsent(vehicleId, OrderType.fromReason(reason), reason, OrderSource.SYSTEM);
    }

    @Override
    public MaintenanceOrder createOrder(UUID vehicleId, OrderType type, String reason, String assignedTo) {
        if (orders.findOpenByVehicleId(vehicleId).isPresent()) {
            throw new IllegalStateException("El recurso " + vehicleId + " ya tiene una orden de mantenimiento abierta");
        }
        VehicleInfo info = vehicles.find(vehicleId)
                .orElseThrow(() -> new NoSuchElementException("Recurso no encontrado: " + vehicleId));
        MaintenanceOrder order = MaintenanceOrder.open(vehicleId, info.vehicleType(), info.zoneId(), type, reason,
                OrderSource.STAFF);
        if (assignedTo != null && !assignedTo.isBlank()) {
            order.assign(assignedTo);
        }
        MaintenanceOrder saved = orders.save(order);
        events.orderCreated(saved);
        return saved;
    }

    private RequestResult openIfAbsent(UUID vehicleId, OrderType type, String reason, OrderSource source) {
        var existing = orders.findOpenByVehicleId(vehicleId);
        if (existing.isPresent()) {
            LOG.info("El recurso {} ya tiene la orden abierta {}: no se duplica", vehicleId, existing.get().getId());
            return new RequestResult(existing.get(), false);
        }
        VehicleInfo info = lookupOrUnknown(vehicleId);
        // Si la Lambda y el evento de telemetría llegan a la vez, el índice único parcial rechaza la segunda orden:
        // la transacción se deshace, el consumidor reintenta y en el reintento ya encuentra la orden existente.
        MaintenanceOrder saved = orders.save(MaintenanceOrder.open(vehicleId, info.vehicleType(), info.zoneId(), type,
                reason, source));
        events.orderCreated(saved);
        return new RequestResult(saved, true);
    }

    private VehicleInfo lookupOrUnknown(UUID vehicleId) {
        try {
            return vehicles.find(vehicleId).orElse(VehicleInfo.unknown());
        } catch (DependencyUnavailableException e) {
            LOG.warn("availability no responde: la orden del recurso {} se crea sin tipo ni zona", vehicleId);
            return VehicleInfo.unknown();
        }
    }

    @Override
    public MaintenanceOrder assign(UUID orderId, String staff) {
        MaintenanceOrder order = get(orderId);
        order.assign(staff);
        return orders.save(order);
    }

    @Override
    public MaintenanceOrder withdraw(UUID orderId) {
        MaintenanceOrder order = get(orderId);
        VehicleInfo info = vehicles.find(order.getVehicleId())
                .orElseThrow(() -> new NoSuchElementException("Recurso no encontrado: " + order.getVehicleId()));
        if (!info.canBeWithdrawn()) {
            throw new IllegalStateException("No se puede retirar el recurso: está " + info.state()
                    + " (espera a que termine el viaje o la reserva)");
        }
        order.withdraw(info.vehicleType(), info.zoneId());
        MaintenanceOrder saved = orders.save(order);
        events.vehicleWithdrawn(saved);
        return saved;
    }

    @Override
    public MaintenanceOrder startTask(UUID orderId) {
        MaintenanceOrder order = get(orderId);
        String state = order.startTask();
        MaintenanceOrder saved = orders.save(order);
        events.vehicleStatusChanged(saved, state);
        return saved;
    }

    @Override
    public MaintenanceOrder completeTask(UUID orderId, String notes) {
        MaintenanceOrder order = get(orderId);
        order.completeTask(notes);
        MaintenanceOrder saved = orders.save(order);
        events.vehicleStatusChanged(saved, "READY_FOR_SERVICE");
        return saved;
    }

    @Override
    public MaintenanceOrder returnToService(UUID orderId, String zoneId) {
        MaintenanceOrder order = get(orderId);
        order.returnToService(zoneId);
        MaintenanceOrder saved = orders.save(order);
        events.vehicleReturnedToService(saved);
        return saved;
    }

    @Override
    public MaintenanceOrder cancel(UUID orderId) {
        MaintenanceOrder order = get(orderId);
        order.cancel();
        return orders.save(order);
    }

    @Override
    @Transactional(readOnly = true)
    public MaintenanceOrder get(UUID orderId) {
        return orders.findById(orderId)
                .orElseThrow(() -> new NoSuchElementException("Orden no encontrada: " + orderId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MaintenanceOrder> list(OrderStatus status, UUID vehicleId) {
        return orders.findAll().stream()
                .filter(o -> status == null || o.getStatus() == status)
                .filter(o -> vehicleId == null || o.getVehicleId().equals(vehicleId))
                .sorted(Comparator.comparing(MaintenanceOrder::getCreatedAt).reversed())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<OrderStatus, Long> stats() {
        Map<OrderStatus, Long> stats = new EnumMap<>(OrderStatus.class);
        for (OrderStatus s : OrderStatus.values()) {
            stats.put(s, orders.countByStatus(s));
        }
        return stats;
    }

    @Override
    public Incident reportIncident(UUID vehicleId, Incident.IncidentType type, String description, String reportedBy,
                                   String reporterRole) {
        Incident incident = Incident.report(vehicleId, type, description, reportedBy, reporterRole);
        if (type.requiresRepair()) {
            RequestResult result = openIfAbsent(vehicleId, OrderType.REPAIR, "INCIDENT_" + type, OrderSource.INCIDENT);
            incident = incident.linkedTo(result.order().getId());
        }
        Incident saved = incidents.save(incident);
        events.incidentReported(saved);
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Incident> incidents(UUID vehicleId) {
        List<Incident> list = vehicleId == null ? incidents.findAll() : incidents.findByVehicleId(vehicleId);
        return list.stream().sorted(Comparator.comparing(Incident::createdAt).reversed()).toList();
    }
}
