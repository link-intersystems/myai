package com.linkintersystems.myai.plugins.payloadbased;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class RouterModel {

    private final ServiceConnection connection;
    private final String model;
    private final String instructions;
    private final ObjectMapper json = new ObjectMapper();

    RouterModel(ServiceConnection connection, String model, String instructions) {
        this.connection = Objects.requireNonNull(connection, "connection");
        this.model = Objects.requireNonNull(model, "model");
        this.instructions = Objects.requireNonNull(instructions, "instructions");
    }

    Classification classify(String text, List<Map<String, String>> routes) {
        HttpResult result = connection.post("/v1/systemone", request(text, routes));
        if (!result.isSuccess()) {
            throw new IllegalStateException("The router model answered " + result.status() + ": " + result.body());
        }
        JsonNode answer = read(result.body()).path("answers").path("route");
        String route = answer.path("choice").asText("");
        if (routes.stream().noneMatch(candidate -> candidate.get("name").equals(route))) {
            throw new IllegalStateException("The router model chose an unknown route: " + route);
        }
        return new Classification(route, probabilities(answer.path("probabilities")), answer.path("confidence").asDouble());
    }

    private String request(String text, List<Map<String, String>> routes) {
        ObjectNode request = json.createObjectNode().put("model", model).put("state", text).put("keep_alive", "30m");
        ObjectNode question = request.putObject("questions").putObject("route").put("type", "choice").put("instructions", instructions);
        ObjectNode criteria = question.putObject("criteria");
        routes.forEach(route -> criteria.put(route.get("name"), route.get("criteria")));
        return request.toString();
    }

    private Map<String, Double> probabilities(JsonNode probabilities) {
        Map<String, Double> values = new LinkedHashMap<>();
        probabilities.properties().forEach(entry -> values.put(entry.getKey(), entry.getValue().asDouble()));
        return values;
    }

    private JsonNode read(String body) {
        try {
            return json.readTree(body);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("The router model sent no JSON", e);
        }
    }

    Optional<Classification> tryClassify(String text, List<Map<String, String>> routes) {
        try {
            return Optional.of(classify(text, routes));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }
}
