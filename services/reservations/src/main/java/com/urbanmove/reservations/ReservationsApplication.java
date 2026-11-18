package com.urbanmove.reservations;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Punto de entrada del microservicio de reservas.
 *
 * <p>Responsabilidades principales:
 * <ul>
 *   <li>Crear, confirmar y cancelar reservas de bicicletas/patinetes.</li>
 *   <li>Expirar reservas no confirmadas (vía scheduling o Lambda).</li>
 *   <li>Publicar eventos de dominio al bus de mensajes (RabbitMQ).</li>
 * </ul>
 */
@SpringBootApplication
@EnableScheduling
public class ReservationsApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReservationsApplication.class, args);
    }
}

