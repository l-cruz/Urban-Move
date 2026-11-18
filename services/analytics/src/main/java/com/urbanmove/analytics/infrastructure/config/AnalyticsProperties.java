package com.urbanmove.analytics.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/**
 * Configuración de analytics (application.yml, prefijo {@code urbanmove}).
 *
 * @param services           URL base de cada microservicio (clave {@code <nombre>-url})
 * @param rabbitmqManagement API de gestión de RabbitMQ, para contar mensajes en las DLQ
 */
@ConfigurationProperties(prefix = "urbanmove")
public record AnalyticsProperties(Map<String, String> services, RabbitManagement rabbitmqManagement) {

    public record RabbitManagement(String url, String username, String password) { }
}
