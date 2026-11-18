package com.urbanmove.identity.domain.port.in;

import com.urbanmove.identity.domain.model.Credential;
import com.urbanmove.identity.domain.model.IssuedToken;
import com.urbanmove.identity.domain.model.Role;
import com.urbanmove.identity.domain.model.TokenClaims;

/** Puerto de entrada: registro, login, validación de tokens y alta de personal. */
public interface IdentityUseCase {

    /** Alta pública de un usuario final (rol USER). Publica UserRegistered para que se cree el perfil. */
    Credential register(String email, String password, String fullName, String phone);

    /** Alta de personal (MAINTENANCE o ADMIN). Solo un ADMIN puede hacerlo. */
    Credential createStaff(TokenClaims requester, String email, String password, Role role, String fullName);

    IssuedToken login(String email, String password);

    TokenClaims validate(String token);
}
