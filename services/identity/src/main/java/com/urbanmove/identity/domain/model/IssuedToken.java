package com.urbanmove.identity.domain.model;

import java.time.Instant;
import java.util.UUID;

/** Token emitido tras un login correcto. */
public record IssuedToken(String accessToken, String tokenType, Instant expiresAt, UUID userId, Role role) { }
