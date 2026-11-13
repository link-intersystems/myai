package com.linkintersystems.myai.plugins.ollama;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.StreamSupport;

final class OllamaApi {

    private final ServiceConnection connection;
    private final ObjectMapper json = new ObjectMapper();

    OllamaApi(ServiceConnection connection) {
        this.connection = Objects.requireNonNull(connection, "connection");
    }

    List<InstalledModel> installed() {
        return models(connection.get("/api/tags")).stream()
                .map(model -> new InstalledModel(model.path("name").asText(), model.path("size").asLong()))
                .toList();
    }

    List<LoadedModel> loaded() {
        return models(connection.get("/api/ps")).stream()
                .map(model -> new LoadedModel(model.path("name").asText(), model.path("size").asLong(),
                        model.path("size_vram").asLong(), model.path("context_length").asLong()))
                .toList();
    }

    HttpResult pull(String model, Consumer<String> status) {
        return connection.postStreaming("/api/pull", body(json.createObjectNode().put("model", model).put("stream", true)),
                line -> {
                    status.accept(progressOf(line));
                    return true;
                });
    }

    HttpResult delete(String model) {
        return connection.delete("/api/delete", body(json.createObjectNode().put("model", model)));
    }

    HttpResult load(String model, String keepAlive) {
        return connection.post("/api/generate", body(json.createObjectNode().put("model", model).put("keep_alive", keepAlive)));
    }

    HttpResult unload(String model) {
        return connection.post("/api/generate", body(json.createObjectNode().put("model", model).put("keep_alive", 0)));
    }

    HttpResult createVariant(String model, String from, int contextLength) {
        ObjectNode request = json.createObjectNode().put("model", model).put("from", from).put("stream", false);
        request.putObject("parameters").put("num_ctx", contextLength);
        return connection.post("/api/create", body(request));
    }

    private List<JsonNode> models(HttpResult result) {
        if (!result.isSuccess()) {
            throw new IllegalStateException("Ollama answered " + result.status() + ": " + result.body());
        }
        return StreamSupport.stream(read(result.body()).path("models").spliterator(), false).toList();
    }

    private String progressOf(String line) {
        JsonNode progress = read(line);
        if (progress.has("error")) {
            return "error: " + progress.path("error").asText();
        }
        long total = progress.path("total").asLong();
        String status = progress.path("status").asText();
        return total > 0 ? status + " " + (100 * progress.path("completed").asLong() / total) + "%" : status;
    }

    private JsonNode read(String text) {
        try {
            return json.readTree(text);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Ollama sent no JSON: " + text, e);
        }
    }

    private String body(ObjectNode request) {
        return request.toString();
    }
}
