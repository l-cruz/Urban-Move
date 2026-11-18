package com.urbanmove.rides.infrastructure.adapter.out.messaging;

import com.urbanmove.common.messaging.DomainEventPublisher;
import com.urbanmove.rides.domain.model.Ride;
import com.urbanmove.rides.domain.port.out.RideEventPublisher;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** Publica RideStarted / RideFinished con los campos que usan availability, history y los data marts. */
@Component
public class RabbitRideEventPublisher implements RideEventPublisher {

    private final DomainEventPublisher publisher;

    public RabbitRideEventPublisher(DomainEventPublisher publisher) {
        this.publisher = publisher;
    }

    @Override
    public void publishRideStarted(Ride ride) {
        publisher.publish("RideStarted", basePayload(ride), ride.getId().toString());
    }

    @Override
    public void publishRideFinished(Ride ride) {
        Map<String, Object> payload = basePayload(ride);
        payload.put("destinationZoneId", ride.getDestinationZoneId());
        payload.put("durationSeconds", ride.getDurationSeconds());
        payload.put("cost", ride.getCost());
        payload.put("destinationValidated", ride.getDestinationValidated());
        publisher.publish("RideFinished", payload, ride.getId().toString());
    }

    private static Map<String, Object> basePayload(Ride ride) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("rideId", ride.getId().toString());
        payload.put("userId", ride.getUserId().toString());
        payload.put("vehicleId", ride.getVehicleId().toString());
        payload.put("vehicleType", ride.getVehicleType());
        payload.put("originZoneId", ride.getOriginZoneId());
        payload.put("reservationId", ride.getReservationId() == null ? null : ride.getReservationId().toString());
        return payload;
    }
}
