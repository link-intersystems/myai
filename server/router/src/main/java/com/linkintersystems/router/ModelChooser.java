package com.linkintersystems.router;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Picks a route for a conversation by asking the System One classifier model. */
@Component
public class ModelChooser {

    public record Choice(String route, String model, JsonNode probabilities, JsonNode confidence) {
    }

    private final RouterProperties properties;
    private final ObjectMapper mapper;
    private final HttpClient client;

    public ModelChooser(RouterProperties properties, ObjectMapper mapper) {
        this.properties = properties;
        this.mapper = mapper;
        this.client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    }

    public Choice choose(JsonNode messages, RouterConfig config) throws IOException, InterruptedException {
        var models = config.models();
        var routingText = extractRoutingText(messages);

        // A single route means the router is disabled in the myai app: nothing to choose.
        if (models.size() == 1 || routingText.isBlank()) {
            var route = config.defaultRoute();
            return new Choice(route, models.get(route), mapper.createObjectNode(), null);
        }

        var criteria = new LinkedHashMap<String, String>();
        config.routes().forEach(route -> criteria.put(route.name(), route.condition()));
        var payload = Map.of(
                "model", config.routerModel(),
                "state", routingText,
                "keep_alive", "30m",
                "questions", Map.of("route", Map.of(
                        "type", "choice",
                        "instructions", config.instructions(),
                        "criteria", criteria)));

        var request = HttpRequest.newBuilder(URI.create(properties.ollamaRouterUrl() + "/v1/systemone"))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(payload)))
                .build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() >= 400) {
            throw new IllegalStateException(
                    "System One returned HTTP " + response.statusCode() + ": " + response.body());
        }

        var answer = mapper.readTree(response.body()).path("answers").path("route");
        var route = answer.path("choice").asText(null);

        if (!models.containsKey(route)) {
            throw new IllegalStateException("Unknown route returned by System One: " + route);
        }

        var probabilities = answer.has("probabilities") ? answer.get("probabilities") : mapper.createObjectNode();
        return new Choice(route, models.get(route), probabilities, answer.get("confidence"));
    }

    /** Prefers the latest user text, which excludes large tool results. */
    static String extractRoutingText(JsonNode messages) {
        var list = new ArrayList<JsonNode>();
        if (messages != null && messages.isArray()) {
            messages.forEach(list::add);
        }

        for (int i = list.size() - 1; i >= 0; i--) {
            var message = list.get(i);
            if (!"user".equals(message.path("role").asText())) {
                continue;
            }
            var text = contentToText(message.path("content"));
            if (!text.isBlank()) {
                return tail(text, 2000);
            }
        }

        List<String> parts = new ArrayList<>();
        for (var message : list.subList(Math.max(0, list.size() - 4), list.size())) {
            var text = contentToText(message.path("content"));
            if (!text.isBlank()) {
                parts.add(text);
            }
        }
        return tail(String.join("\n", parts), 12000);
    }

    private static String contentToText(JsonNode content) {
        if (content.isTextual()) {
            return content.asText();
        }
        if (!content.isArray()) {
            return "";
        }
        var parts = new ArrayList<String>();
        for (var block : content) {
            if ("text".equals(block.path("type").asText()) && block.path("text").isTextual()) {
                parts.add(block.get("text").asText());
            }
        }
        return String.join("\n", parts);
    }

    private static String tail(String text, int length) {
        return text.length() <= length ? text : text.substring(text.length() - length);
    }
}
