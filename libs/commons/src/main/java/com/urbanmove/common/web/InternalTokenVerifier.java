package com.urbanmove.common.web;

import com.urbanmove.common.error.UnauthorizedException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Protege los endpoints /internal/** (los llaman las Lambdas) con un token compartido en la cabecera
 * X-Internal-Token. Comparación en tiempo constante para no filtrar información por tiempos de respuesta.
 */
public class InternalTokenVerifier {

    public static final String HEADER = "X-Internal-Token";

    private final byte[] expected;

    public InternalTokenVerifier(String expectedToken) {
        this.expected = expectedToken.getBytes(StandardCharsets.UTF_8);
    }

    public void verify(String token) {
        if (token == null || !MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), expected)) {
            throw new UnauthorizedException("Token interno ausente o incorrecto");
        }
    }
}
