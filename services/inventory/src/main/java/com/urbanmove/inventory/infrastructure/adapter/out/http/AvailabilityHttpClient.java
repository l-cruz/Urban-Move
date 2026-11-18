package com.urbanmove.inventory.infrastructure.adapter.out.http;

import com.urbanmove.common.error.DependencyUnavailableException;
import com.urbanmove.inventory.domain.port.out.OperationalStateQuery;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;
import java.util.UUID;

/** Adaptador HTTP hacia availability para conocer el estado operativo antes de una baja. */
@Component
public class AvailabilityHttpClient implements OperationalStateQuery {

    private final RestClient client;

    public AvailabilityHttpClient(RestClient.Builder builder,
                                  @Value("${urbanmove.services.availability-url}") String baseUrl) {
        this.client = builder.baseUrl(baseUrl).build();
    }

    @Override
    public Optional<String> stateOf(UUID vehicleId) {
        try {
            StateView view = client.get().uri("/api/v1/availability/vehicles/{id}", vehicleId)
                    .retrieve().body(StateView.class);
            return Optional.ofNullable(view).map(StateView::state);
        } catch (HttpClientErrorException.NotFound e) {
            return Optional.empty();
        } catch (RestClientException e) {
            throw new DependencyUnavailableException("availability", e);
        }
    }

    record StateView(String state) { }
}
