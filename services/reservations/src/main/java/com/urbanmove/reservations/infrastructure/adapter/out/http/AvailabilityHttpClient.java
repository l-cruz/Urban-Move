package com.urbanmove.reservations.infrastructure.adapter.out.http;

import com.urbanmove.common.error.DependencyUnavailableException;
import com.urbanmove.reservations.domain.model.VehicleSnapshot;
import com.urbanmove.reservations.domain.port.out.VehicleAvailabilityQuery;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;
import java.util.UUID;

/**
 * Adaptador HTTP hacia availability. El RestClient lleva timeouts y propaga X-Correlation-Id (urbanmove-commons).
 * Si availability no responde, se lanza DependencyUnavailableException (HTTP 503): reservar sin saber el estado
 * del recurso podría reservar uno que está en mantenimiento, así que aquí se prefiere fallar de forma explícita.
 */
@Component
public class AvailabilityHttpClient implements VehicleAvailabilityQuery {

    private final RestClient client;

    public AvailabilityHttpClient(RestClient.Builder builder,
                                  @Value("${urbanmove.services.availability-url}") String baseUrl) {
        this.client = builder.baseUrl(baseUrl).build();
    }

    @Override
    public Optional<VehicleSnapshot> find(UUID vehicleId) {
        try {
            VehicleView view = client.get().uri("/api/v1/availability/vehicles/{id}", vehicleId)
                    .retrieve().body(VehicleView.class);
            return Optional.ofNullable(view)
                    .map(v -> new VehicleSnapshot(v.vehicleId(), v.vehicleType(), v.zoneId(), v.state()));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            throw new DependencyUnavailableException("availability", e);
        }
    }

    /** Subconjunto del JSON de availability que necesita reservas (tolerante a campos nuevos). */
    record VehicleView(UUID vehicleId, String vehicleType, String zoneId, String state) { }
}
