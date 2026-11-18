package com.urbanmove.relocation;

import com.urbanmove.relocation.application.usecase.RelocationService;
import com.urbanmove.relocation.domain.model.RelocationOrder;
import com.urbanmove.relocation.domain.model.RelocationStatus;
import com.urbanmove.relocation.domain.port.in.RelocationUseCase.ProposalResult;
import com.urbanmove.relocation.domain.port.out.RelocationEventPublisher;
import com.urbanmove.relocation.domain.port.out.RelocationOrderRepository;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RelocationTest {

    @Test
    void lifecycleAssignedInProgressCompleted() {
        RelocationOrder o = RelocationOrder.create("ZONE-4", "ZONE-1", 3, "DEMAND_DEFICIT",
                RelocationOrder.Origin.SYSTEM);
        o.assign("equipo-norte");
        o.start();
        o.complete(List.of(UUID.randomUUID(), UUID.randomUUID()));

        assertEquals(RelocationStatus.COMPLETED, o.getStatus());
        assertEquals(2, o.getVehiclesMoved());
        assertNotNull(o.delaySeconds());
    }

    @Test
    void cannotCompleteWithoutStartingNorUseSameZone() {
        RelocationOrder o = RelocationOrder.create("ZONE-4", "ZONE-1", 3, null, RelocationOrder.Origin.STAFF);
        assertThrows(IllegalStateException.class, () -> o.complete(List.of()));
        assertThrows(IllegalArgumentException.class,
                () -> RelocationOrder.create("ZONE-1", "ZONE-1", 1, null, RelocationOrder.Origin.STAFF));
    }

    @Test
    void systemProposalIsIdempotentPerTargetZone() {
        RelocationOrderRepository repo = Mockito.mock(RelocationOrderRepository.class);
        RelocationEventPublisher events = Mockito.mock(RelocationEventPublisher.class);
        RelocationService service = new RelocationService(repo, events, 3, 30);
        RelocationOrder open = RelocationOrder.create("ZONE-4", "ZONE-1", 3, null, RelocationOrder.Origin.SYSTEM);
        when(repo.findOpenByTargetZone("ZONE-1")).thenReturn(Optional.of(open));

        ProposalResult result = service.propose("ZONE-1", "ZONE-4", "DEMAND_DEFICIT");

        assertFalse(result.created());
        verify(repo, never()).save(any());
        verify(events, never()).hotspotDetected(anyString(), anyString(), anyString());
    }

    @Test
    void proposeRespectsCompletedOrderCooldown() {
        RelocationOrderRepository repo = Mockito.mock(RelocationOrderRepository.class);
        RelocationEventPublisher events = Mockito.mock(RelocationEventPublisher.class);
        // cooldown de 30 minutos
        RelocationService service = new RelocationService(repo, events, 3, 30);

        // No hay orden abierta hacia ZONE-1
        when(repo.findOpenByTargetZone("ZONE-1")).thenReturn(Optional.empty());

        // Hay una orden completada hace 5 minutos (dentro del cooldown de 30 min)
        RelocationOrder completed = RelocationOrder.restore(
                UUID.randomUUID(), "ZONE-4", "ZONE-1", 3, 2, "DEMAND_DEFICIT",
                RelocationOrder.Origin.SYSTEM, RelocationStatus.COMPLETED, "equipo-norte",
                Instant.now().minusSeconds(600), null, null, Instant.now().minusSeconds(300));
        when(repo.findRecentCompletedByTargetZone(anyString(), any(Instant.class)))
                .thenReturn(Optional.of(completed));

        ProposalResult result = service.propose("ZONE-1", "ZONE-4", "DEMAND_DEFICIT");

        assertFalse(result.created());
        verify(repo, never()).save(any());
        verify(events, never()).hotspotDetected(anyString(), anyString(), anyString());
        verify(events, never()).orderCreated(any());
    }
}
