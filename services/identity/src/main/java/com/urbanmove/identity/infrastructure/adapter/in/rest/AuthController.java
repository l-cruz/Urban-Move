package com.urbanmove.identity.infrastructure.adapter.in.rest;

import com.urbanmove.common.error.UnauthorizedException;
import com.urbanmove.identity.domain.model.Credential;
import com.urbanmove.identity.domain.model.IssuedToken;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.domain.model.TokenClaims;
import com.urbanmove.identity.domain.port.in.IdentityUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

/** API de autenticación. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Identity", description = "Registro, login, tokens y roles")
public class AuthController {

    private final IdentityUseCase useCase;

    public AuthController(IdentityUseCase useCase) {
        this.useCase = useCase;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Registrar un usuario final (crea también su perfil vía evento UserRegistered)")
    public AccountResponse register(@Valid @RequestBody RegisterRequest r) {
        return AccountResponse.from(useCase.register(r.email(), r.password(), r.fullName(), r.phone()));
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión: devuelve un JWT (Authorization: Bearer ...)")
    public IssuedToken login(@Valid @RequestBody LoginRequest r) {
        return useCase.login(r.email(), r.password());
    }

    @GetMapping("/validate")
    @Operation(summary = "Validar un token y devolver usuario y rol (lo pueden usar otros servicios o las apps)")
    public TokenClaims validate(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth) {
        return useCase.validate(bearer(auth));
    }

    @PostMapping("/staff")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Alta de personal de mantenimiento o administración (requiere token de ADMIN)")
    public AccountResponse createStaff(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String auth,
                                       @Valid @RequestBody StaffRequest r) {
        TokenClaims requester = useCase.validate(bearer(auth));
        return AccountResponse.from(useCase.createStaff(requester, r.email(), r.password(), r.role(),
                r.fullName()));
    }

    private static String bearer(String header) {
        if (header == null || !header.startsWith("Bearer ")) {
            throw new UnauthorizedException("Falta la cabecera Authorization: Bearer <token>");
        }
        return header.substring("Bearer ".length()).trim();
    }

    public record RegisterRequest(@NotBlank String email, @NotBlank String password, @NotBlank String fullName,
                                  String phone) { }

    public record LoginRequest(@NotBlank String email, @NotBlank String password) { }

    public record StaffRequest(@NotBlank String email, @NotBlank String password, @NotNull Role role,
                               String fullName) { }

    public record AccountResponse(UUID userId, String email, Role role, Instant createdAt) {
        static AccountResponse from(Credential c) {
            return new AccountResponse(c.getId(), c.getEmail(), c.getRole(), c.getCreatedAt());
        }
    }
}
