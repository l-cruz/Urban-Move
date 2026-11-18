package com.urbanmove.identity.infrastructure.adapter.out.security;

import com.urbanmove.common.error.UnauthorizedException;
import com.urbanmove.identity.domain.model.Credential;
import com.urbanmove.identity.domain.model.IssuedToken;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.domain.model.TokenClaims;
import com.urbanmove.identity.domain.port.out.TokenService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * JWT firmado con HMAC-SHA256. El secreto llega por la variable JWT_SECRET (nunca en el repositorio salvo el valor
 * de desarrollo de .env.example) y debe tener al menos 32 bytes.
 */
@Component
public class JwtTokenService implements TokenService {

    static final String ISSUER = "urbanmove-identity";

    private final SecretKey key;
    private final long expirationMs;

    public JwtTokenService(@Value("${urbanmove.jwt.secret}") String secret,
                           @Value("${urbanmove.jwt.expiration-ms:86400000}") long expirationMs) {
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET debe tener al menos 32 caracteres");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    @Override
    public IssuedToken issue(Credential c) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusMillis(expirationMs);
        String token = Jwts.builder()
                .issuer(ISSUER)
                .subject(c.getId().toString())
                .claim("email", c.getEmail())
                .claim("role", c.getRole().name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(key)
                .compact();
        return new IssuedToken(token, "Bearer", expiresAt, c.getId(), c.getRole());
    }

    @Override
    public TokenClaims parse(String token) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("Falta el token");
        }
        try {
            Claims claims = Jwts.parser().verifyWith(key).requireIssuer(ISSUER).build()
                    .parseSignedClaims(token).getPayload();
            return new TokenClaims(UUID.fromString(claims.getSubject()), claims.get("email", String.class),
                    Role.valueOf(claims.get("role", String.class)), claims.getExpiration().toInstant());
        } catch (JwtException | IllegalArgumentException e) {
            throw new UnauthorizedException("Token no válido o caducado");
        }
    }
}
