package com.urbanmove.relocation.domain.port.out;

import com.urbanmove.relocation.domain.model.RelocationOrder;

import java.util.List;
import java.util.UUID;

/** Puerto de salida: eventos de recolocación. */
public interface RelocationEventPublisher {

    void hotspotDetected(String zoneId, String surplusZoneId, String reason);

    void orderCreated(RelocationOrder order);

    void statusChanged(RelocationOrder order);

    void orderCompleted(RelocationOrder order, List<UUID> movedVehicleIds);
}
