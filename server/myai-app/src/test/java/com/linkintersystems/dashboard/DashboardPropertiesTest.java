package com.linkintersystems.dashboard;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.net.URI;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashboardPropertiesTest {
    private final jakarta.validation.Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private static DashboardProperties.Server server(String name, String url) {
        return new DashboardProperties.Server(name, URI.create(url), null, null, null, null);
    }

    @Test
    void bindsServersFromConfigurationWithTheirApi() {
        var source = new MapConfigurationPropertySource(Map.of(
                "dashboard.refresh-seconds", "5",
                "dashboard.timeout-seconds", "3",
                "dashboard.servers[0].name", "AI Main",
                "dashboard.servers[0].url", "http://a:11434",
                "dashboard.servers[1].name", "Strata",
                "dashboard.servers[1].url", "http://strata:8080",
                "dashboard.servers[1].token", "secret",
                "dashboard.servers[1].api", "openai"));

        var properties = new Binder(source).bind("dashboard", DashboardProperties.class).get();

        assertEquals(DashboardProperties.Api.OLLAMA, properties.servers().get(0).api());
        assertEquals(DashboardProperties.Api.OPENAI, properties.servers().get(1).api());
        assertEquals("secret", properties.servers().get(1).token());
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
