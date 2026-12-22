package com.linkintersystems.myai.plugins.ollama;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.plugin.api.ModelProgress;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

final class PullProgress {

    private static final Set<String> FINISHING = Set.of("verifying sha256 digest", "writing manifest", "removing unused layers",
            "success");

    private final String line;
    private final ObjectMapper json = new ObjectMapper();

    PullProgress(String line) {
        this.line = Objects.requireNonNull(line, "line");
    }

    Optional<ModelProgress> progress() {
        return line.startsWith("{") ? read().flatMap(this::progressOf) : Optional.empty();
    }

    private Optional<ModelProgress> progressOf(JsonNode update) {
        String status = update.path("status").asText();
        if (update.has("error") || status.isBlank()) {
            return Optional.empty();
        }
        long total = update.path("total").asLong();
        if (total > 0) {
            long completed = Math.clamp(update.path("completed").asLong(), 0, total);
            return Optional.of(new ModelProgress((double) completed / total,
                    status + " " + new JobProgress(status, completed, total, false).size()));
        }
        return Optional.of(new ModelProgress(FINISHING.contains(status) ? 1 : 0, status));
    }

    private Optional<JsonNode> read() {
        try {
            return Optional.of(json.readTree(line));
        } catch (JsonProcessingException e) {
            return Optional.empty();
        }
    }
}
