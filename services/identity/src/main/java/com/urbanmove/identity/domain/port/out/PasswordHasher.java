package com.urbanmove.identity.domain.port.out;

/** Puerto de salida: hash de contraseñas (nunca se guardan en claro). */
public interface PasswordHasher {

    String hash(String rawPassword);

    boolean matches(String rawPassword, String hash);
}
