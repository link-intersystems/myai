package com.linkintersystems.myai.plugins.routing;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;

public final class RouteTable {

    private final ObjectMapper json = new ObjectMapper();

    public List<Map<String, String>> read(String stored) {
        if (stored == null || stored.isBlank()) {
            return List.of();
        }
        try {
            return json.readValue(stored, new TypeReference<List<Map<String, String>>>() {
            });
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Stored routes are no JSON route list", e);
        }
    }

    public String write(List<Map<String, String>> routes) {
        try {
            return json.writeValueAsString(routes);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot write routes", e);
        }
    }
}
