package com.linkintersystems.myai.plugins.ollama;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.StreamSupport;

final class OllamaApi {

    private static final List<String> COPIED_FIELDS = List.of("template", "system", "renderer", "parser");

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

    HttpResult pull(String model, JobStatus status) {
        return streamed("/api/pull", json.createObjectNode().put("model", model).put("stream", true), status);
    }

    HttpResult delete(String model) {
        return connection.delete("/api/delete", body(json.createObjectNode().put("model", model)));
    }

    HttpResult load(String model, KeepAlive keepAlive, JobStatus status) {
        status.report(new JobProgress("loading"));
        ObjectNode request = json.createObjectNode().put("model", model);
        keepAlive.writeTo(request);
        return streamed("/api/generate", request, status);
    }

    HttpResult unload(String model) {
        return connection.post("/api/generate", body(json.createObjectNode().put("model", model).put("keep_alive", 0)));
    }

    HttpResult createVariant(String model, String from, VariantChanges changes, JobStatus status) {
        ObjectNode request = json.createObjectNode().put("model", model).put("from", from).put("stream", true);
        if (changes.changesParameters()) {
            putChanges(request.putObject("parameters"), changes);
        }
        return streamed("/api/create", request, status);
    }

    ModelSource source(String model, ModelsStorage storage) {
        HttpResult shown = connection.post("/api/show", body(json.createObjectNode().put("model", model)));
        if (!shown.isSuccess()) {
            throw new IllegalStateException("Ollama answered " + shown.status() + ": " + shown.body());
        }
        JsonNode show = read(shown.body());
        String ggufPath = show.path("modelfile").asText().lines()
                .filter(line -> line.startsWith("FROM "))
                .map(line -> line.substring("FROM ".length()).strip())
                .findFirst()
                .filter(storage::isBlob)
                .orElseThrow(() -> new IllegalStateException(model + " has no local GGUF file to quantize"));
        return new ModelSource(ggufPath, copiedFields(show), new ModelParameters(show.path("parameters").asText()).values());
    }

    HttpResult createFromBlob(String model, String digest, ModelSource source, VariantChanges changes, JobStatus status) {
        ObjectNode request = json.createObjectNode().put("model", model).put("stream", true);
        request.putObject("files").put("model.gguf", digest);
        new TreeMap<>(source.fields()).forEach(request::put);
        ObjectNode parameters = json.valueToTree(new TreeMap<>(source.parameters()));
        putChanges(parameters, changes);
        if (!parameters.isEmpty()) {
            request.set("parameters", parameters);
        }
        return streamed("/api/create", request, status);
    }

    private void putChanges(ObjectNode parameters, VariantChanges changes) {
        changes.contextLength().ifPresent(length -> parameters.put("num_ctx", length));
        changes.batchSize().ifPresent(size -> parameters.put("num_batch", size));
    }

    private Map<String, String> copiedFields(JsonNode show) {
        Map<String, String> fields = new LinkedHashMap<>();
        for (String field : COPIED_FIELDS) {
            String value = show.path(field).asText();
            if (!value.isBlank()) {
                fields.put(field, value);
            }
        }
        return fields;
    }

    private HttpResult streamed(String path, ObjectNode request, JobStatus status) {
        return connection.postStreaming(path, body(request), line -> {
            JobProgress progress = progressOf(line);
            if (!progress.status().isEmpty() || progress.failed()) {
                status.report(progress);
            }
            return !progress.failed() && !status.cancelled();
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
