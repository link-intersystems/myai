package com.linkintersystems.myai.plugins.ollama;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import java.util.List;
import java.util.Optional;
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

    HttpResult pull(String model, Consumer<JobProgress> status) {
        return streamed("/api/pull", json.createObjectNode().put("model", model).put("stream", true), status);
    }

    HttpResult delete(String model) {
        return connection.delete("/api/delete", body(json.createObjectNode().put("model", model)));
    }

    HttpResult load(String model, KeepAlive keepAlive, Consumer<JobProgress> status) {
        status.accept(new JobProgress("loading"));
        ObjectNode request = json.createObjectNode().put("model", model);
        keepAlive.writeTo(request);
        return streamed("/api/generate", request, status);
    }

    HttpResult unload(String model) {
        return connection.post("/api/generate", body(json.createObjectNode().put("model", model).put("keep_alive", 0)));
    }

    HttpResult createVariant(String model, String from, VariantChanges changes, Consumer<JobProgress> status) {
        ObjectNode request = json.createObjectNode().put("model", model).put("from", from).put("stream", true);
        changes.quantization().ifPresent(type -> request.put("quantize", type));
        if (changes.changesParameters()) {
            ObjectNode parameters = request.putObject("parameters");
            changes.contextLength().ifPresent(length -> parameters.put("num_ctx", length));
            changes.batchSize().ifPresent(size -> parameters.put("num_batch", size));
        }
        return streamed("/api/create", request, status);
    }

    private HttpResult streamed(String path, ObjectNode request, Consumer<JobProgress> status) {
        return connection.postStreaming(path, body(request), line -> {
            JobProgress progress = progressOf(line);
            if (!progress.status().isEmpty() || progress.failed()) {
                status.accept(progress);
            }
            return !progress.failed();
        });
    }

    private List<JsonNode> models(HttpResult result) {
        if (!result.isSuccess()) {
            throw new IllegalStateException("Ollama answered " + result.status() + ": " + result.body());
        }
        return StreamSupport.stream(read(result.body()).path("models").spliterator(), false).toList();
    }

    private JobProgress progressOf(String line) {
        JsonNode progress = read(line);
        if (progress.has("error")) {
            return new JobProgress("error: " + progress.path("error").asText(), 0, 0, true);
        }
        return new JobProgress(progress.path("status").asText(), progress.path("completed").asLong(),
                progress.path("total").asLong(), false);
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
