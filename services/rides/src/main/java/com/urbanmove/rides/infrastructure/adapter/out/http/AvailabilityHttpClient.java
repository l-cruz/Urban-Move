package com.urbanmove.rides.infrastructure.adapter.out.http;

import com.urbanmove.common.error.DependencyUnavailableException;
import com.urbanmove.rides.domain.model.VehicleSnapshot;
import com.urbanmove.rides.domain.port.out.VehicleAvailabilityQuery;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;
import java.util.UUID;

/** Adaptador HTTP hacia availability (timeouts y correlación configurados en urbanmove-commons). */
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
            VehicleView v = client.get().uri("/api/v1/availability/vehicles/{id}", vehicleId)
                    .retrieve().body(VehicleView.class);
            return Optional.ofNullable(v).map(x -> new VehicleSnapshot(x.vehicleId(), x.vehicleType(), x.zoneId(),
                    x.state(), x.reservedBy(), x.reservationId()));
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            throw new DependencyUnavailableException("availability", e);
        }
    }

    record VehicleView(UUID vehicleId, String vehicleType, String zoneId, String state, UUID reservedBy,
                       UUID reservationId) { }
}
