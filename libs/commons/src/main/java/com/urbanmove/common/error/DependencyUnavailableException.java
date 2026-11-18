package com.urbanmove.common.error;

/**
 * Otro microservicio no responde (caído, timeout o error 5xx). Se traduce a HTTP 503 para que el cliente sepa
 * que es un fallo temporal y puede reintentar; nunca se deja escapar la excepción de red tal cual.
 */
public class DependencyUnavailableException extends RuntimeException {

    private final String dependency;

    public DependencyUnavailableException(String dependency, Throwable cause) {
        super("El servicio '" + dependency + "' no está disponible en este momento. Inténtalo de nuevo.", cause);
        this.dependency = dependency;
    }

    public String getDependency() {
        return dependency;
    }
}
