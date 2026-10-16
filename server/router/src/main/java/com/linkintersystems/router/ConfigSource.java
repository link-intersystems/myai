package com.linkintersystems.router;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/** Asks the myai app for the routing table on every call, so edits there apply immediately. */
@Component
public class ConfigSource {
    private static final Logger log = LoggerFactory.getLogger(ConfigSource.class);

    public record Loaded(RouterConfig config, String source) {
    }

    private final RouterProperties properties;
    private final ObjectMapper mapper;
    private final HttpClient client;

    public ConfigSource(RouterProperties properties, ObjectMapper mapper) {
        this.properties = properties;
        this.mapper = mapper;
        this.client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.configTimeout())
                .build();
    }

    /** The myai app's configuration, or the built-in defaults on any failure. */
    public Loaded load() {
        try {
            var request = HttpRequest.newBuilder(URI.create(properties.myaiAppUrl() + "/api/router-config"))
                    .timeout(properties.configTimeout())
                    .build();
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());

            // The app answers 404 while nothing has been saved there.
            if (response.statusCode() == 404) {
                return defaults();
            }
            if (response.statusCode() >= 400) {
                throw new IllegalStateException("HTTP " + response.statusCode());
            }
            return new Loaded(mapper.readValue(response.body(), RouterConfig.class).validate(), "myai-app");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return defaults();
        } catch (Exception e) {
            log.warn("ROUTER CONFIG ERROR, using defaults: {}: {}", e.getClass().getSimpleName(), e.getMessage());
            return defaults();
        }
    }

    private Loaded defaults() {
        return new Loaded(properties.defaults(), "default");
    }
}
