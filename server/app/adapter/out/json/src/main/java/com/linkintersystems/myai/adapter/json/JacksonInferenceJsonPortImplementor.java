package com.linkintersystems.myai.adapter.json;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.Effort;
import com.linkintersystems.myai.plugin.api.RequestKind;
import com.linkintersystems.myai.port.out.router.InferenceJsonPort;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

public final class JacksonInferenceJsonPortImplementor implements InferenceJsonPort {

    private static final int LATEST_USER_TEXT_LIMIT = 2000;
    private static final int RECENT_TEXT_LIMIT = 12000;
    private static final int RECENT_MESSAGES = 4;
    private static final String UNKNOWN_CREATION = "1970-01-01T00:00:00Z";

    private final ObjectMapper json = new ObjectMapper();

    @Override
    public Optional<String> model(byte[] body) {
        return object(body).map(request -> request.path("model")).filter(JsonNode::isTextual).map(JsonNode::asText);
    }

    @Override
    public String routingText(RequestKind kind, byte[] body) {
        return object(body).map(request -> latestUserText(request.path("messages"))).orElse("");
    }

    @Override
    public byte[] withModel(byte[] body, String model) {
        return object(body).map(request -> {
            ((ObjectNode) request).put("model", model);
            return bytes(request);
        }).orElse(body);
    }

    @Override
    public byte[] withEffort(ApiFlavor api, byte[] body, Effort effort) {
        return object(body).map(request -> {
            ObjectNode object = (ObjectNode) request;
            if (effort == Effort.OFF) {
                disableThinking(api, object);
            } else if (api == ApiFlavor.ANTHROPIC) {
                objectIn(object, "output_config").put("effort", anthropicEffort(effort));
            } else {
                object.put("reasoning_effort", openAiEffort(effort));
            }
            return bytes(object);
        }).orElse(body);
    }

    private void disableThinking(ApiFlavor api, ObjectNode request) {
        if (api == ApiFlavor.ANTHROPIC) {
            request.putObject("thinking").put("type", "disabled");
            removeEffortOfOutputConfig(request);
        } else {
            request.put("reasoning_effort", "none");
            objectIn(request, "chat_template_kwargs").put("enable_thinking", false);
        }
    }

    private void removeEffortOfOutputConfig(ObjectNode request) {
        if (request.path("output_config") instanceof ObjectNode outputConfig) {
            outputConfig.remove("effort");
            if (outputConfig.isEmpty()) {
                request.remove("output_config");
            }
        }
    }

    private ObjectNode objectIn(ObjectNode request, String field) {
        JsonNode existing = request.path(field);
        return existing.isObject() ? (ObjectNode) existing : request.putObject(field);
    }

    private String anthropicEffort(Effort effort) {
        return effort.name().toLowerCase(Locale.ROOT);
    }

    private String openAiEffort(Effort effort) {
        return effort == Effort.MAX ? "high" : effort.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public byte[] modelList(ApiFlavor api, List<String> models) {
        return bytes(api == ApiFlavor.ANTHROPIC ? anthropicModelList(models) : openAiModelList(models));
    }

    private ObjectNode openAiModelList(List<String> models) {
        ObjectNode list = json.createObjectNode().put("object", "list");
        ArrayNode data = list.putArray("data");
        models.forEach(model -> data.addObject().put("id", model).put("object", "model").put("owned_by", "myai"));
        return list;
    }

    private ObjectNode anthropicModelList(List<String> models) {
        ObjectNode list = json.createObjectNode();
        ArrayNode data = list.putArray("data");
        models.forEach(model -> data.addObject().put("type", "model").put("id", model).put("display_name", model)
                .put("created_at", UNKNOWN_CREATION));
        list.put("has_more", false);
        list.put("first_id", models.isEmpty() ? null : models.getFirst());
        list.put("last_id", models.isEmpty() ? null : models.getLast());
        return list;
    }

    @Override
    public byte[] error(RequestKind kind, int status, String message) {
        ObjectNode error = json.createObjectNode();
        if (kind == RequestKind.MESSAGES) {
            error.put("type", "error").putObject("error").put("type", anthropicType(status)).put("message", message);
        } else {
            error.putObject("error").put("message", message).put("type", status >= 500 ? "server_error" : "invalid_request_error")
                    .put("code", status);
        }
        return bytes(error);
    }

    private String latestUserText(JsonNode messages) {
        List<JsonNode> all = StreamSupport.stream(messages.spliterator(), false).toList();
        return all.reversed().stream()
                .filter(message -> "user".equals(message.path("role").asText()))
                .map(message -> textOf(message.path("content")))
                .filter(text -> !text.isBlank())
                .findFirst()
                .map(text -> tail(text, LATEST_USER_TEXT_LIMIT))
                .orElseGet(() -> tail(recentText(all), RECENT_TEXT_LIMIT));
    }

    private String recentText(List<JsonNode> messages) {
        return messages.subList(Math.max(0, messages.size() - RECENT_MESSAGES), messages.size()).stream()
                .map(message -> textOf(message.path("content")))
                .filter(text -> !text.isBlank())
                .collect(Collectors.joining("\n"));
    }

    private String tail(String text, int limit) {
        return text.length() <= limit ? text : text.substring(text.length() - limit);
    }

    private String textOf(JsonNode content) {
        if (content.isTextual()) {
            return content.asText();
        }
        return StreamSupport.stream(content.spliterator(), false)
                .filter(part -> "text".equals(part.path("type").asText()))
                .map(part -> part.path("text").asText())
                .collect(Collectors.joining("\n"));
    }

    private String anthropicType(int status) {
        return switch (status) {
            case 400 -> "invalid_request_error";
            case 401 -> "authentication_error";
            case 404 -> "not_found_error";
            case 429 -> "rate_limit_error";
            case 529 -> "overloaded_error";
            default -> status >= 500 ? "api_error" : "invalid_request_error";
        };
    }

    private Optional<JsonNode> object(byte[] body) {
        try {
            JsonNode node = json.readTree(body);
            return node != null && node.isObject() ? Optional.of(node) : Optional.empty();
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private byte[] bytes(JsonNode node) {
        try {
            return json.writeValueAsBytes(node);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot write JSON", e);
        }
    }
}
