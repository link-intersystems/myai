package com.linkintersystems.myai.plugins.ollama;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.plugin.api.InstalledModel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.StreamSupport;

final class ModelList {

    private static final String INCOMPLETE = "incomplete ";

    private final String output;
    private final ObjectMapper json = new ObjectMapper();

    ModelList(String output) {
        this.output = Objects.requireNonNull(output, "output");
    }

    List<InstalledModel> models() {
        Map<String, InstalledModel> models = new LinkedHashMap<>();
        output.lines().filter(line -> line.startsWith("{")).findFirst()
                .ifPresent(tags -> tags(tags).forEach(model -> models.put(model.name(), model)));
        output.lines().filter(line -> line.startsWith(INCOMPLETE))
                .map(line -> new PullMarker(line.substring(INCOMPLETE.length())).model())
                .filter(name -> !name.isBlank())
                .forEach(name -> models.put(name, incomplete(name, models.get(name))));
        return List.copyOf(models.values());
    }

    private InstalledModel incomplete(String name, InstalledModel listed) {
        return new InstalledModel(name, listed == null ? 0 : listed.sizeBytes(), false);
    }

    private List<InstalledModel> tags(String tags) {
        JsonNode models = read(tags).path("models");
        return StreamSupport.stream(models.spliterator(), false)
                .filter(model -> !model.path("name").asText().isBlank())
                .map(model -> new InstalledModel(model.path("name").asText(), Math.max(0, model.path("size").asLong()), true))
                .toList();
    }

    private JsonNode read(String text) {
        try {
            return json.readTree(text);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Ollama listed no JSON: " + text, e);
        }
    }
}
