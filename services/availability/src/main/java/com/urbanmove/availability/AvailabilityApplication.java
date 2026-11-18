package com.urbanmove.availability;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Mantiene qué recursos pueden reservarse en cada momento. */
@SpringBootApplication
public class AvailabilityApplication {
    public static void main(String[] args) {
        SpringApplication.run(AvailabilityApplication.class, args);
    }
}

