package com.linkintersystems.myai.plugins.agentsupport;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;
import java.io.IOException;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

final class Json {

    private final ObjectMapper mapper = new ObjectMapper();

    JsonNode parse(byte[] content) {
        Objects.requireNonNull(content, "content");
        try {
            return content.length == 0 ? MissingNode.getInstance() : mapper.readTree(content);
        } catch (IOException e) {
            return MissingNode.getInstance();
        }
    }

    JsonNode parse(String content) {
        Objects.requireNonNull(content, "content");
        try {
            return mapper.readTree(content);
        } catch (JsonProcessingException e) {
            return MissingNode.getInstance();
        }
    }

    String text(JsonNode content) {
        if (content.isTextual()) {
            return content.asText();
        }
        if (content.isArray()) {
            return StreamSupport.stream(content.spliterator(), false)
                    .map(part -> part.isTextual() ? part.asText() : part.path("text").asText(""))
                    .filter(text -> !text.isEmpty())
                    .collect(Collectors.joining("\n"));
        }
        return content.isMissingNode() || content.isNull() ? "" : content.toString();
    }

    String compact(JsonNode node) {
        return node.isMissingNode() ? "" : node.isTextual() ? node.asText() : node.toString();
    }
}
