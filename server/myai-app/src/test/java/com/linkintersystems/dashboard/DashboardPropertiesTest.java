package com.linkintersystems.dashboard;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardPropertiesTest {
    private final jakarta.validation.Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private static DashboardProperties.Server server(String name, String url) {
        return new DashboardProperties.Server(name, URI.create(url), null, null);
    }

    @Test
    void rejectsServersWithTheSameName() {
        var properties = new DashboardProperties(5, 3,
                List.of(server("AI Main", "http://a:11434"), server("AI Main", "http://b:11434")));

        var violations = validator.validate(properties);

        assertEquals(1, violations.size());
        assertEquals("server names must be unique", violations.iterator().next().getMessage());
    }

    @Test
    void acceptsDistinctNames() {
        var properties = new DashboardProperties(5, 3,
                List.of(server("AI Main", "http://a:11434"), server("AI Router", "http://b:11435")));

        assertTrue(validator.validate(properties).isEmpty());
    }
}
