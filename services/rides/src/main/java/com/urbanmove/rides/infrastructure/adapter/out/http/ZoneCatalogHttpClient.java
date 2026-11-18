package com.urbanmove.rides.infrastructure.adapter.out.http;

import com.urbanmove.common.error.DependencyUnavailableException;
import com.urbanmove.rides.domain.model.ParkingCheck;
import com.urbanmove.rides.domain.port.out.ZoneCatalogQuery;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Adaptador HTTP hacia zone-catalog: ¿se puede aparcar en esta zona? */
@Component
public class ZoneCatalogHttpClient implements ZoneCatalogQuery {

    private final RestClient client;

    public ZoneCatalogHttpClient(RestClient.Builder builder,
                                 @Value("${urbanmove.services.zones-url}") String baseUrl) {
        this.client = builder.baseUrl(baseUrl).build();
    }

    @Override
    public ParkingCheck checkParking(String zoneId) {
        try {
            ParkingView view = client.get().uri("/api/v1/zones/{id}/parking", zoneId)
                    .retrieve().body(ParkingView.class);
            return view != null && view.allowed() ? ParkingCheck.ALLOWED : ParkingCheck.NOT_ALLOWED;
        } catch (HttpClientErrorException.NotFound e) {
            return ParkingCheck.UNKNOWN_ZONE;
        } catch (RestClientException e) {
            throw new DependencyUnavailableException("zone-catalog", e);
        }
    }

    record ParkingView(String zoneId, boolean allowed, String reason) { }
}
