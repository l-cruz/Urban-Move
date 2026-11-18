package com.urbanmove.relocation.domain.port.in;

import com.urbanmove.relocation.domain.model.RelocationOrder;
import com.urbanmove.relocation.domain.model.RelocationStatus;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Puerto de entrada: órdenes de recolocación. */
public interface RelocationUseCase {

    /**
     * Propuesta del sistema a partir de la demanda (Lambda relocation-proposer). Idempotente por zona de destino:
     * si ya hay una orden abierta hacia esa zona se devuelve esa con {@code created=false}.
     */
    ProposalResult propose(String targetZoneId, String sourceZoneId, String reason);

    RelocationOrder create(String sourceZoneId, String targetZoneId, Integer vehiclesToMove, String reason);

    RelocationOrder assign(UUID orderId, String staff);

    RelocationOrder start(UUID orderId);

    RelocationOrder complete(UUID orderId, List<UUID> movedVehicleIds);

    RelocationOrder cancel(UUID orderId);

    RelocationOrder get(UUID orderId);

    List<RelocationOrder> list(RelocationStatus status);

    Map<RelocationStatus, Long> stats();

    record ProposalResult(RelocationOrder order, boolean created) { }
}
