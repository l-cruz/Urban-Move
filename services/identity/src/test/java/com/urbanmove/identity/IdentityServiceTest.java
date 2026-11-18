package com.urbanmove.identity;

import com.urbanmove.common.error.UnauthorizedException;
import com.urbanmove.identity.application.usecase.IdentityService;
import com.urbanmove.identity.domain.model.Credential;
import com.urbanmove.identity.domain.model.IssuedToken;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.domain.model.TokenClaims;
import com.urbanmove.identity.domain.port.out.CredentialRepository;
import com.urbanmove.identity.domain.port.out.IdentityEventPublisher;
import com.urbanmove.identity.infrastructure.adapter.out.security.BCryptPasswordHasher;
import com.urbanmove.identity.infrastructure.adapter.out.security.JwtTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class IdentityServiceTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-123";

    private CredentialRepository repository;
    private IdentityEventPublisher events;
    private IdentityService service;
    private final BCryptPasswordHasher hasher = new BCryptPasswordHasher();
    private final JwtTokenService tokens = new JwtTokenService(SECRET, 60_000);

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(CredentialRepository.class);
        events = Mockito.mock(IdentityEventPublisher.class);
        service = new IdentityService(repository, hasher, tokens, events);
        when(repository.save(any(Credential.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void registerNormalizesEmailHashesPasswordAndPublishesEvent() {
        Credential c = service.register("  Ana@Example.COM ", "una-clave-larga", "Ana", null);

        assertEquals("ana@example.com", c.getEmail());
        assertEquals(Role.USER, c.getRole());
        assertEquals(true, hasher.matches("una-clave-larga", c.getPasswordHash()));
        verify(events).userRegistered(c, "Ana", null);
    }

    @Test
    void rejectsShortPasswordsAndDuplicates() {
        assertThrows(IllegalArgumentException.class, () -> service.register("a@b.com", "corta", "A", null));
        when(repository.existsByEmail("a@b.com")).thenReturn(true);
        assertThrows(IllegalStateException.class, () -> service.register("a@b.com", "suficientemente", "A", null));
    }

    @Test
    void loginIssuesATokenThatValidatesWithTheRole() {
        Credential stored = Credential.register("tec@urbanmove.local", hasher.hash("clave-segura"), Role.MAINTENANCE);
        when(repository.findByEmail("tec@urbanmove.local")).thenReturn(Optional.of(stored));

        IssuedToken token = service.login("tec@urbanmove.local", "clave-segura");
        TokenClaims claims = service.validate(token.accessToken());

        assertEquals(stored.getId(), claims.userId());
        assertEquals(Role.MAINTENANCE, claims.role());
    }

    @Test
    void wrongPasswordAndTamperedTokensAreRejected() {
        Credential stored = Credential.register("a@b.com", hasher.hash("clave-segura"), Role.USER);
        when(repository.findByEmail("a@b.com")).thenReturn(Optional.of(stored));

        assertThrows(UnauthorizedException.class, () -> service.login("a@b.com", "otra-clave"));
        assertThrows(UnauthorizedException.class, () -> service.validate("no.es.un.jwt"));
    }

    @Test
    void onlyAdminsCanCreateStaff() {
        TokenClaims user = new TokenClaims(UUID.randomUUID(), "u@b.com", Role.USER, Instant.now());
        TokenClaims admin = new TokenClaims(UUID.randomUUID(), "admin@b.com", Role.ADMIN, Instant.now());

        assertThrows(SecurityException.class,
                () -> service.createStaff(user, "t@b.com", "clave-segura", Role.MAINTENANCE, "T"));
        assertEquals(Role.MAINTENANCE,
                service.createStaff(admin, "t@b.com", "clave-segura", Role.MAINTENANCE, "T").getRole());
    }
}
