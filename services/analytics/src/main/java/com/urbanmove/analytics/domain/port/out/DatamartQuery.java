package com.urbanmove.analytics.domain.port.out;

import com.urbanmove.analytics.domain.model.AnalyticsModels.DemandRow;
import com.urbanmove.analytics.domain.model.AnalyticsModels.FleetStatus;
import com.urbanmove.analytics.domain.model.AnalyticsModels.HourlyDemand;
import com.urbanmove.analytics.domain.model.AnalyticsModels.MaintenanceDowntime;
import com.urbanmove.analytics.domain.model.AnalyticsModels.OriginDestination;
import com.urbanmove.analytics.domain.model.AnalyticsModels.ZoneStatus;

import java.util.List;

/**
 * Puerto de salida: lectura de los data marts (esquema dm de la base datamarts). Solo lectura: los escribe la
 * Lambda datamart-builder. Lanza DependencyUnavailableException si la base de datos no responde.
 */
public interface DatamartQuery {

    FleetStatus fleet();

    List<DemandRow> demand(int hours, String zoneId, String vehicleType);

    List<HourlyDemand> demandByHour(int hours);

    List<ZoneStatus> zones();

    List<OriginDestination> topOriginDestinations(int limit);

    MaintenanceDowntime maintenanceDowntime();
}
