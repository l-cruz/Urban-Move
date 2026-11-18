package com.urbanmove.analytics.domain.port.in;

import com.urbanmove.analytics.domain.model.AnalyticsModels.DemandRow;
import com.urbanmove.analytics.domain.model.AnalyticsModels.FleetStatus;
import com.urbanmove.analytics.domain.model.AnalyticsModels.HourlyDemand;
import com.urbanmove.analytics.domain.model.AnalyticsModels.MaintenanceDowntime;
import com.urbanmove.analytics.domain.model.AnalyticsModels.OrdersSummary;
import com.urbanmove.analytics.domain.model.AnalyticsModels.OriginDestination;
import com.urbanmove.analytics.domain.model.AnalyticsModels.Overview;
import com.urbanmove.analytics.domain.model.AnalyticsModels.SystemHealth;
import com.urbanmove.analytics.domain.model.AnalyticsModels.ZoneStatus;

import java.util.List;

/** Puerto de entrada: consultas agregadas que alimentan el dashboard operativo. */
public interface AnalyticsUseCase {

    FleetStatus fleet();

    List<DemandRow> demand(int hours, String zoneId, String vehicleType);

    List<HourlyDemand> demandByHour(int hours);

    List<ZoneStatus> zones();

    List<OriginDestination> topOriginDestinations(int limit);

    MaintenanceDowntime maintenanceDowntime();

    OrdersSummary orders();

    SystemHealth health();

    Overview overview();
}
