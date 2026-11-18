package com.urbanmove.forwarder;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Puente de eventos: consume TODOS los eventos de dominio del exchange {@code urbanmove.events}
 * (RabbitMQ) y los reenvía a la cola SQS de ingesta, de donde los recoge la Lambda analytic-ingestion.
 * No tiene base de datos: es un adaptador sin estado, escalable con réplicas.
 */
@SpringBootApplication
public class EventForwarderApplication {
    public static void main(String[] args) {
        SpringApplication.run(EventForwarderApplication.class, args);
    }
}
