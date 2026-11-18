package com.urbanmove.rides.domain.port.out;

import com.urbanmove.rides.domain.model.Ride;

/** Puerto de salida: eventos RideStarted y RideFinished. */
public interface RideEventPublisher {

    void publishRideStarted(Ride ride);

    void publishRideFinished(Ride ride);
}
