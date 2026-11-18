package com.urbanmove.reservations.infrastructure.adapter.in.rest;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * DTO de petición para crear una reserva. La zona y el tipo de recurso no se aceptan del cliente: los fija el
 * servicio de disponibilidad, que es el dueño de esa información.
 */
public record CreateReservationRequest(
        @NotNull UUID userId,
        @NotNull UUID vehicleId
) { }
