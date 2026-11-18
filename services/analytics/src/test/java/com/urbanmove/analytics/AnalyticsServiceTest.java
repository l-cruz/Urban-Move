package com.urbanmove.analytics;

import com.urbanmove.analytics.application.usecase.AnalyticsService;
import com.urbanmove.analytics.domain.model.AnalyticsModels.OrderStats;
import com.urbanmove.analytics.domain.model.AnalyticsModels.Overview;
import com.urbanmove.analytics.domain.model.AnalyticsModels.QueueDepth;
import com.urbanmove.analytics.domain.model.AnalyticsModels.ServiceHealth;
import com.urbanmove.analytics.domain.model.AnalyticsModels.SystemHealth;
import com.urbanmove.analytics.domain.port.out.DatamartQuery;
import com.urbanmove.analytics.domain.port.out.OperationsQuery;
import com.urbanmove.common.error.DependencyUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AnalyticsServiceTest {

    private DatamartQuery datamarts;
    private OperationsQuery operations;
    private AnalyticsService service;

    @BeforeEach
    void setUp() {
        datamarts = Mockito.mock(DatamartQuery.class);
        operations = Mockito.mock(OperationsQuery.class);
        service = new AnalyticsService(datamarts, operations);
        when(operations.maintenanceOrders()).thenReturn(new OrderStats(true, Map.of("OPEN", 2L)));
        when(operations.relocationOrders()).thenReturn(OrderStats.unavailable());
        when(operations.servicesHealth()).thenReturn(List.of(new ServiceHealth("rides", "UP", 12L),
                new ServiceHealth("history", "UNREACHABLE", null)));
        when(operations.deadLetterQueues()).thenReturn(Optional.of(List.of(new QueueDepth("history.events.dlq", 3),
                new QueueDepth("availability.events.dlq", 1))));
    }

    @Test
    void healthCountsServicesUpAndFailedEventsInDlqs() {
        SystemHealth health = service.health();

        assertEquals(1, health.servicesUp());
        assertEquals(2, health.servicesTotal());
        assertEquals(4, health.failedEvents());
    }

    @Test
    void overviewDegradesWhenDatamartsOrServicesAreDown() {
        when(datamarts.fleet()).thenThrow(new DependencyUnavailableException("datamarts", null));

        Overview overview = service.overview();

        assertNull(overview.fleet());
        assertTrue(overview.unavailableSources().contains("datamarts"));
        assertTrue(overview.unavailableSources().contains("relocation"));
        assertTrue(overview.orders().maintenance().available());
    }

    @Test
    void timeWindowIsClampedToOneWeek() {
        service.demand(10_000, null, null);
        verify(datamarts).demand(eq(168), Mockito.isNull(), Mockito.isNull());
        service.demandByHour(0);
        verify(datamarts).demandByHour(anyInt());
    }
}
