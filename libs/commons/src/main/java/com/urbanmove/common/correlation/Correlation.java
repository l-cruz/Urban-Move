package com.urbanmove.common.correlation;

import org.slf4j.MDC;

/**
 * Identificador de correlación de un flujo (petición HTTP → eventos → consumidores → logs).
 * Vive en el MDC de SLF4J, así aparece en cada línea de log con el patrón {@code correlationId=%X{correlationId}}.
 */
public final class Correlation {

    public static final String HEADER = "X-Correlation-Id";
    public static final String MDC_KEY = "correlationId";

    private Correlation() { }

    public static String current() {
        return MDC.get(MDC_KEY);
    }

    /** Correlación actual o, si no hay, el valor indicado (p. ej. el id de la entidad). */
    public static String currentOr(String fallback) {
        String id = current();
        return id == null || id.isBlank() ? fallback : id;
    }

    public static void set(String id) {
        if (id != null && !id.isBlank()) {
            MDC.put(MDC_KEY, id);
        }
    }

    public static void clear() {
        MDC.remove(MDC_KEY);
    }
}
