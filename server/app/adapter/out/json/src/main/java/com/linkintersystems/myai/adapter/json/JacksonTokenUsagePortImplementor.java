package com.linkintersystems.myai.adapter.json;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.domain.throughput.GeneratedTokens;
import com.linkintersystems.myai.port.out.throughput.TokenUsagePort;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

public final class JacksonTokenUsagePortImplementor implements TokenUsagePort {

    private static final String SSE_DATA = "data:";

    private final ObjectMapper json = new ObjectMapper();

    @Override
    public Optional<GeneratedTokens> generatedTokens(byte[] responseBody) {
        Objects.requireNonNull(responseBody, "responseBody");
        return documents(new String(responseBody, StandardCharsets.UTF_8)).stream().map(this::generatedTokensOf)
                .flatMap(Optional::stream).reduce((earlier, later) -> later);
    }

    private List<JsonNode> documents(String body) {
        List<String> lines = body.lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
        if (lines.stream().anyMatch(line -> line.startsWith(SSE_DATA))) {
            return parsedEach(lines.stream().filter(line -> line.startsWith(SSE_DATA))
                    .map(line -> line.substring(SSE_DATA.length()).strip()));
        }
        List<JsonNode> jsonLines = parsedEach(lines.stream());
        return jsonLines.isEmpty() ? parsed(body).map(List::of).orElse(List.of()) : jsonLines;
    }

    private List<JsonNode> parsedEach(Stream<String> texts) {
        return texts.map(this::parsed).flatMap(Optional::stream).toList();
    }

    private Optional<JsonNode> parsed(String text) {
        try {
            return Optional.of(json.readTree(text)).filter(JsonNode::isObject);
        } catch (JsonProcessingException e) {
            return Optional.empty();
        }
    }

    private Optional<GeneratedTokens> generatedTokensOf(JsonNode document) {
        if (document.path("eval_count").canConvertToLong()) {
            return Optional.of(ollamaGeneratedTokens(document));
        }
        return usageOf(document).flatMap(this::outputTokens).map(count -> new GeneratedTokens(count, Optional.empty()));
    }

    private GeneratedTokens ollamaGeneratedTokens(JsonNode document) {
        Optional<Duration> evalDuration = Optional.of(document.path("eval_duration")).filter(JsonNode::canConvertToLong)
                .map(JsonNode::asLong).filter(nanos -> nanos > 0).map(Duration::ofNanos);
        return new GeneratedTokens(document.path("eval_count").asLong(), evalDuration);
    }

    private Optional<JsonNode> usageOf(JsonNode document) {
        return Stream.of(document.path("usage"), document.path("response").path("usage")).filter(JsonNode::isObject).findFirst();
    }

    private Optional<Long> outputTokens(JsonNode usage) {
        return Stream.of(usage.path("output_tokens"), usage.path("completion_tokens")).filter(JsonNode::canConvertToLong)
                .map(JsonNode::asLong).findFirst();
    }
}
