package com.urbanmove.rides;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Punto de entrada del microservicio de viajes.
 *
 * <p>Responsabilidades:
 * <ul>
 *   <li>Iniciar y finalizar viajes sobre vehículos reservados o disponibles.</li>
 *   <li>Registrar zona de destino al finalizar.</li>
 *   <li>Publicar eventos RideStarted / RideFinished al bus de mensajes.</li>
 * </ul>
 */
@SpringBootApplication
public class RidesApplication {
    public static void main(String[] args) {
        SpringApplication.run(RidesApplication.class, args);
    }
}

