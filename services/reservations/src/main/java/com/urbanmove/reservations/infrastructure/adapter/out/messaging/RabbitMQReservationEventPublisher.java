package com.urbanmove.reservations.infrastructure.adapter.out.messaging;

import com.urbanmove.common.messaging.DomainEventPublisher;
import com.urbanmove.reservations.domain.model.Reservation;
import com.urbanmove.reservations.domain.port.out.ReservationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Adaptador de salida: publica eventos de dominio en RabbitMQ con el sobre común de docs/events
 * (eventId, eventType, schemaVersion, source, correlationId, timestamp, payload).
 */
@Component
public class RabbitMQReservationEventPublisher implements ReservationEventPublisher {

    private final DomainEventPublisher publisher;

    public RabbitMQReservationEventPublisher(DomainEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publishReservationCreated(Reservation reservation) {
        publish("VehicleReserved", reservation);
    }

    @Override
    public void publishReservationConfirmed(Reservation reservation) {
        publish("ReservationConfirmed", reservation);
    }

    @Override
    public void publishReservationCancelled(Reservation reservation) {
        publish("ReservationCancelled", reservation);
    }

    @Override
    public void publishReservationExpired(Reservation reservation) {
        publish("ReservationExpired", reservation);
    }

    private void publish(String eventType, Reservation reservation) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("reservationId", reservation.getId().toString());
        payload.put("userId", reservation.getUserId().toString());
        payload.put("vehicleId", reservation.getVehicleId().toString());
        payload.put("vehicleType", reservation.getVehicleType());
        payload.put("zoneId", reservation.getZoneId());
        payload.put("status", reservation.getStatus().name());
        // Sin correlación en curso (p. ej. la Lambda de expiración) se usa el id de la reserva para poder seguir
        // todo su ciclo de vida.
        publisher.publish(eventType, payload, reservation.getId().toString());
    }
}
