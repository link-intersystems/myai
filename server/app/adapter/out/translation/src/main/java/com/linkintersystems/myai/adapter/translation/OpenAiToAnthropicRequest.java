package com.linkintersystems.myai.adapter.translation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

final class OpenAiToAnthropicRequest {

    private static final int DEFAULT_MAX_TOKENS = 4096;

    private final JsonNodeFactory nodes = JsonNodeFactory.instance;

    ObjectNode convert(JsonNode openAi) {
        ObjectNode anthropic = nodes.objectNode();
        copy(openAi, "model", anthropic, "model");
        anthropic.put("max_tokens", openAi.path("max_completion_tokens").asInt(openAi.path("max_tokens").asInt(DEFAULT_MAX_TOKENS)));
        copy(openAi, "temperature", anthropic, "temperature");
        copy(openAi, "top_p", anthropic, "top_p");
        if (openAi.path("stop").isTextual()) {
            anthropic.putArray("stop_sequences").add(openAi.path("stop").asText());
        } else {
            copy(openAi, "stop", anthropic, "stop_sequences");
        }
        if (openAi.path("stream").asBoolean(false)) {
            anthropic.put("stream", true);
        }
        List<String> system = new ArrayList<>();
        ArrayNode messages = anthropic.putArray("messages");
        openAi.path("messages").forEach(message -> message(message, messages, system));
        if (!system.isEmpty()) {
            anthropic.put("system", String.join("\n", system));
        }
        tools(openAi.path("tools"), anthropic);
        toolChoice(openAi.path("tool_choice"), anthropic);
        return anthropic;
    }

    private void message(JsonNode message, ArrayNode messages, List<String> system) {
        String role = message.path("role").asText();
        switch (role) {
            case "system", "developer" -> system.add(textOf(message.path("content")));
            case "tool" -> {
                ObjectNode result = nodes.objectNode().put("type", "tool_result")
                        .put("tool_use_id", message.path("tool_call_id").asText()).put("content", textOf(message.path("content")));
                lastUserBlocks(messages).add(result);
            }
            case "assistant" -> assistant(message, messages);
            default -> user(message.path("content"), messages);
        }
    }

    private void assistant(JsonNode message, ArrayNode messages) {
        ArrayNode blocks = nodes.arrayNode();
        String text = textOf(message.path("content"));
        if (!text.isEmpty()) {
            blocks.addObject().put("type", "text").put("text", text);
        }
        message.path("tool_calls").forEach(call -> blocks.addObject().put("type", "tool_use").put("id", call.path("id").asText())
                .put("name", call.path("function").path("name").asText())
                .set("input", arguments(call.path("function").path("arguments").asText("{}"))));
        messages.addObject().put("role", "assistant").set("content", blocks);
    }

    private void user(JsonNode content, ArrayNode messages) {
        ArrayNode blocks = lastUserBlocks(messages);
        if (content.isTextual()) {
            blocks.addObject().put("type", "text").put("text", content.asText());
            return;
        }
        content.forEach(part -> {
            switch (part.path("type").asText()) {
                case "text" -> blocks.addObject().put("type", "text").put("text", part.path("text").asText());
                case "image_url" -> image(part.path("image_url").path("url").asText(), blocks);
                default -> {
                }
            }
        });
    }

    private void image(String url, ArrayNode blocks) {
        ObjectNode source = blocks.addObject().put("type", "image").putObject("source");
        if (url.startsWith("data:") && url.contains(";base64,")) {
            source.put("type", "base64").put("media_type", url.substring(5, url.indexOf(';')))
                    .put("data", url.substring(url.indexOf(";base64,") + 8));
        } else {
            source.put("type", "url").put("url", url);
        }
    }

    private ArrayNode lastUserBlocks(ArrayNode messages) {
        JsonNode last = messages.isEmpty() ? null : messages.get(messages.size() - 1);
        if (last != null && "user".equals(last.path("role").asText())) {
            return (ArrayNode) last.path("content");
        }
        return messages.addObject().put("role", "user").putArray("content");
    }

    private void tools(JsonNode tools, ObjectNode anthropic) {
        if (!tools.isArray() || tools.isEmpty()) {
            return;
        }
        ArrayNode converted = anthropic.putArray("tools");
        tools.forEach(tool -> {
            JsonNode function = tool.path("function");
            ObjectNode out = converted.addObject().put("name", function.path("name").asText());
            copy(function, "description", out, "description");
            out.set("input_schema", function.has("parameters") ? function.get("parameters") : nodes.objectNode().put("type", "object"));
        });
    }

    private void toolChoice(JsonNode choice, ObjectNode anthropic) {
        if (choice.isTextual()) {
            switch (choice.asText()) {
                case "auto" -> anthropic.putObject("tool_choice").put("type", "auto");
                case "required" -> anthropic.putObject("tool_choice").put("type", "any");
                case "none" -> anthropic.putObject("tool_choice").put("type", "none");
                default -> {
                }
            }
        } else if (choice.isObject()) {
            anthropic.putObject("tool_choice").put("type", "tool").put("name", choice.path("function").path("name").asText());
        }
    }

    private JsonNode arguments(String json) {
        try {
            JsonNode parsed = new ObjectMapper().readTree(json);
            return parsed != null && parsed.isObject() ? parsed : nodes.objectNode();
        } catch (IOException e) {
            return nodes.objectNode();
        }
    }

    private String textOf(JsonNode content) {
        if (content.isTextual()) {
            return content.asText();
        }
        StringBuilder text = new StringBuilder();
        content.forEach(part -> {
            if ("text".equals(part.path("type").asText())) {
                text.append(text.isEmpty() ? "" : "\n").append(part.path("text").asText());
            }
        });
        return text.toString();
    }

    private void copy(JsonNode from, String field, ObjectNode to, String target) {
        if (from.has(field) && !from.get(field).isNull()) {
            to.set(target, from.get(field));
        }
    }
}
