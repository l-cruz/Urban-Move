package com.urbanmove.common.error;

/** Credenciales o token ausentes o inválidos (HTTP 401). */
public class UnauthorizedException extends RuntimeException {

    public UnauthorizedException(String message) {
        super(message);
    }
}
