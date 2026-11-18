package com.urbanmove.analytics.domain.port.out;

import com.urbanmove.analytics.domain.model.AnalyticsModels.OrderStats;
import com.urbanmove.analytics.domain.model.AnalyticsModels.QueueDepth;
import com.urbanmove.analytics.domain.model.AnalyticsModels.ServiceHealth;

import java.util.List;
import java.util.Optional;

/**
 * Puerto de salida: datos operacionales en tiempo real que no están en los data marts (estado de las órdenes en
 * sus servicios dueños, salud de cada microservicio y profundidad de las DLQ). Nunca lanza excepciones: si una
 * fuente no responde se indica en el resultado.
 */
public interface OperationsQuery {

    OrderStats maintenanceOrders();

    OrderStats relocationOrders();

    List<ServiceHealth> servicesHealth();

    /** Vacío si la API de gestión de RabbitMQ no responde. */
    Optional<List<QueueDepth>> deadLetterQueues();
}
