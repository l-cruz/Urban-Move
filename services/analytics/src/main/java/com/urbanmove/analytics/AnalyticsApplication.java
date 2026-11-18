package com.urbanmove.analytics;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Analítica operacional: consultas agregadas sobre los data marts y salud del sistema. Alimenta el dashboard.
 * Solo lee: no tiene base de datos propia con estado (los data marts los escribe la Lambda datamart-builder).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class AnalyticsApplication {
    public static void main(String[] args) {
        SpringApplication.run(AnalyticsApplication.class, args);
    }
}
