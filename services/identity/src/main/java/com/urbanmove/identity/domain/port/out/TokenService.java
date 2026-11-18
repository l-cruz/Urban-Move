package com.urbanmove.identity.domain.port.out;

import com.urbanmove.identity.domain.model.Credential;
import com.urbanmove.identity.domain.model.IssuedToken;
import com.urbanmove.identity.domain.model.TokenClaims;

/** Puerto de salida: emisión y verificación de tokens (JWT firmado). */
public interface TokenService {

    IssuedToken issue(Credential credential);

    /** Lanza UnauthorizedException si el token no es válido o ha caducado. */
    TokenClaims parse(String token);
}
