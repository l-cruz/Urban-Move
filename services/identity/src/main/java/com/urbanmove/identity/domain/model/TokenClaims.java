package com.urbanmove.identity.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Contenido de un token válido. */
public record TokenClaims(UUID userId, String email, Role role, Instant expiresAt) { }
