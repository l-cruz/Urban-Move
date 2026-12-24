package com.urbanmove.common.logging;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.urbanmove.common.correlation.Correlation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(OutputCaptureExtension.class)
class JsonLoggingTest {

    private static final Logger LOG = LoggerFactory.getLogger(JsonLoggingTest.class);

    @Configuration
    static class EmptyApplication { }

    @Test
    void everyLineIsJsonWithServiceAndCorrelationId(CapturedOutput output) throws Exception {
        try (ConfigurableApplicationContext ignored = new SpringApplicationBuilder(EmptyApplication.class)
                .web(WebApplicationType.NONE)
                .run("--spring.application.name=servicio-prueba")) {
            Correlation.set("demo-001");
            LOG.error("Fallo con \"comillas\"\ny dos lineas", new IllegalStateException("causa"));
        } finally {
            Correlation.clear();
        }

        ObjectMapper mapper = new ObjectMapper();
        JsonNode last = null;
        for (String line : output.getOut().strip().split("\\R")) {
            if (line.isBlank()) {
                continue;
            }
            JsonNode node = mapper.readTree(line);
            assertEquals("servicio-prueba", node.path("service").asText());
            if (node.path("logger_name").asText().equals(JsonLoggingTest.class.getName())
                    && node.path("level").asText().equals("ERROR")) {
                last = node;
            }
        }
        assertEquals("demo-001", last.path("correlationId").asText());
        assertEquals("Fallo con \"comillas\"\ny dos lineas", last.path("message").asText());
        assertTrue(last.path("stack_trace").asText().contains("IllegalStateException: causa"));
        assertTrue(last.path("@timestamp").asText().endsWith("Z"));
    }
}
