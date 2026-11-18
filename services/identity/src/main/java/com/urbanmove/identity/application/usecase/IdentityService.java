package com.urbanmove.identity.application.usecase;

import com.urbanmove.common.error.UnauthorizedException;
import com.urbanmove.identity.domain.model.Credential;
import com.urbanmove.identity.domain.model.IssuedToken;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.domain.model.TokenClaims;
import com.urbanmove.identity.domain.port.in.IdentityUseCase;
import com.urbanmove.identity.domain.port.out.CredentialRepository;
import com.urbanmove.identity.domain.port.out.IdentityEventPublisher;
import com.urbanmove.identity.domain.port.out.PasswordHasher;
import com.urbanmove.identity.domain.port.out.TokenService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Casos de uso de identidad. */
@Service
@Transactional
public class IdentityService implements IdentityUseCase {

    /** Mismo mensaje para email inexistente y contraseña incorrecta: no revela qué cuentas existen. */
    static final String BAD_CREDENTIALS = "Email o contraseña incorrectos";

    private final CredentialRepository repository;
    private final PasswordHasher hasher;
    private final TokenService tokens;
    private final IdentityEventPublisher events;

    public IdentityService(CredentialRepository repository, PasswordHasher hasher, TokenService tokens,
                           IdentityEventPublisher events) {
        this.repository = repository;
        this.hasher = hasher;
        this.tokens = tokens;
        this.events = events;
    }

    @Override
    public Credential register(String email, String password, String fullName, String phone) {
        return create(email, password, Role.USER, fullName, phone);
    }

    @Override
    public Credential createStaff(TokenClaims requester, String email, String password, Role role, String fullName) {
        if (requester == null || requester.role() != Role.ADMIN) {
            throw new SecurityException("Solo un administrador puede dar de alta personal");
        }
        if (role == Role.USER) {
            throw new IllegalArgumentException("Los usuarios finales se registran por /register");
        }
        return create(email, password, role, fullName, null);
    }

    private Credential create(String email, String password, Role role, String fullName, String phone) {
        String normalized = Credential.normalizeEmail(email);
        Credential.validatePassword(password);
        if (repository.existsByEmail(normalized)) {
            throw new IllegalStateException("Ya existe una cuenta con ese email");
        }
        Credential saved = repository.save(Credential.register(normalized, hasher.hash(password), role));
        events.userRegistered(saved, fullName, phone);
        return saved;
    }

    @Override
    public IssuedToken login(String email, String password) {
        Credential credential = repository.findByEmail(Credential.normalizeEmail(email))
                .orElseThrow(() -> new UnauthorizedException(BAD_CREDENTIALS));
        if (!hasher.matches(password == null ? "" : password, credential.getPasswordHash())) {
            throw new UnauthorizedException(BAD_CREDENTIALS);
        }
        if (!credential.isActive()) {
            throw new SecurityException("La cuenta está desactivada");
        }
        credential.recordLogin();
        repository.save(credential);
        return tokens.issue(credential);
    }

    @Override
    @Transactional(readOnly = true)
    public TokenClaims validate(String token) {
        return tokens.parse(token);
    }
}
