package com.urbanmove.common.web;

import com.urbanmove.common.correlation.Correlation;
import com.urbanmove.common.correlation.CorrelationIdFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Piezas web comunes a todos los microservicios: filtro de correlación, errores, token interno, CORS para las
 * apps cliente y llamadas HTTP salientes con timeouts y propagación del X-Correlation-Id.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class WebSupportAutoConfiguration {

    @Bean
    FilterRegistrationBean<CorrelationIdFilter> correlationIdFilter() {
        FilterRegistrationBean<CorrelationIdFilter> registration =
                new FilterRegistrationBean<>(new CorrelationIdFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    @Bean
    CommonExceptionHandler commonExceptionHandler() {
        return new CommonExceptionHandler();
    }

    @Bean
    InternalTokenVerifier internalTokenVerifier(@Value("${urbanmove.internal.token:dev-internal-token}") String token) {
        return new InternalTokenVerifier(token);
    }

    /**
     * Timeouts explícitos en toda llamada entre servicios: un servicio lento no bloquea hilos indefinidamente,
     * y el que llama decide (error 503 o degradación funcional).
     */
    @Bean
    RestClientCustomizer urbanmoveRestClientCustomizer(
            @Value("${urbanmove.http.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${urbanmove.http.read-timeout-ms:3000}") int readTimeoutMs) {
        return builder -> {
            SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
            factory.setConnectTimeout(connectTimeoutMs);
            factory.setReadTimeout(readTimeoutMs);
            builder.requestFactory(factory).requestInterceptor((request, body, execution) -> {
                String correlationId = Correlation.current();
                if (correlationId != null) {
                    request.getHeaders().set(Correlation.HEADER, correlationId);
                }
                return execution.execute(request, body);
            });
        };
    }

    /** Las apps web (usuarios, mantenimiento, dashboard) llaman a las APIs desde el navegador. */
    @Bean
    WebMvcConfigurer urbanmoveCors(@Value("${urbanmove.cors.allowed-origins:*}") String[] origins) {
        return new WebMvcConfigurer() {
            @Override
            public void addCorsMappings(CorsRegistry registry) {
                registry.addMapping("/api/**").allowedOrigins(origins)
                        .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                        .exposedHeaders(Correlation.HEADER);
            }
        };
    }
}
