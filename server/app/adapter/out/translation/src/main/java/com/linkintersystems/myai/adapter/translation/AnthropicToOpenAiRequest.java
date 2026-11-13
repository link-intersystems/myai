package com.linkintersystems.myai.adapter.translation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

final class AnthropicToOpenAiRequest {

    private final JsonNodeFactory nodes = JsonNodeFactory.instance;

    ObjectNode convert(JsonNode anthropic) {
        ObjectNode openAi = nodes.objectNode();
        copy(anthropic, "model", openAi, "model");
        copy(anthropic, "max_tokens", openAi, "max_tokens");
        copy(anthropic, "temperature", openAi, "temperature");
        copy(anthropic, "top_p", openAi, "top_p");
        copy(anthropic, "stop_sequences", openAi, "stop");
        if (anthropic.path("stream").asBoolean(false)) {
            openAi.put("stream", true);
            openAi.putObject("stream_options").put("include_usage", true);
        }
        ArrayNode messages = openAi.putArray("messages");
        system(anthropic.path("system"), messages);
        anthropic.path("messages").forEach(message -> message(message, messages));
        tools(anthropic.path("tools"), openAi);
        toolChoice(anthropic.path("tool_choice"), openAi);
        return openAi;
    }

    private void system(JsonNode system, ArrayNode messages) {
        String text = textOf(system);
        if (!text.isEmpty()) {
            messages.addObject().put("role", "system").put("content", text);
        }
    }

    private void message(JsonNode message, ArrayNode messages) {
        String role = message.path("role").asText();
        JsonNode content = message.path("content");
        if (content.isTextual()) {
            messages.addObject().put("role", role).put("content", content.asText());
        } else if ("assistant".equals(role)) {
            assistant(content, messages);
        } else {
            user(content, messages);
        }
    }

    private void assistant(JsonNode blocks, ArrayNode messages) {
        ObjectNode assistant = nodes.objectNode().put("role", "assistant");
        String text = textOf(blocks);
        assistant.put("content", text.isEmpty() ? null : text);
        ArrayNode calls = nodes.arrayNode();
        blocks.forEach(block -> {
            if ("tool_use".equals(block.path("type").asText())) {
                ObjectNode call = calls.addObject().put("id", block.path("id").asText()).put("type", "function");
                call.putObject("function").put("name", block.path("name").asText()).put("arguments", block.path("input").toString());
            }
        });
        if (!calls.isEmpty()) {
            assistant.set("tool_calls", calls);
        }
        messages.add(assistant);
    }

    private void user(JsonNode blocks, ArrayNode messages) {
        blocks.forEach(block -> {
            if ("tool_result".equals(block.path("type").asText())) {
                messages.addObject().put("role", "tool").put("tool_call_id", block.path("tool_use_id").asText())
                        .put("content", textOf(block.path("content")));
            }
        });
        ArrayNode parts = nodes.arrayNode();
        blocks.forEach(block -> part(block, parts));
        if (!parts.isEmpty()) {
            messages.addObject().put("role", "user").set("content", parts);
        }
    }

    private void part(JsonNode block, ArrayNode parts) {
        switch (block.path("type").asText()) {
            case "text" -> parts.addObject().put("type", "text").put("text", block.path("text").asText());
            case "image" -> {
                JsonNode source = block.path("source");
                String url = "base64".equals(source.path("type").asText())
                        ? "data:" + source.path("media_type").asText() + ";base64," + source.path("data").asText()
                        : source.path("url").asText();
                parts.addObject().put("type", "image_url").putObject("image_url").put("url", url);
            }
            default -> {
            }
        }
    }

    private void tools(JsonNode tools, ObjectNode openAi) {
        if (!tools.isArray() || tools.isEmpty()) {
            return;
        }
        ArrayNode converted = openAi.putArray("tools");
        tools.forEach(tool -> {
            ObjectNode function = converted.addObject().put("type", "function").putObject("function")
                    .put("name", tool.path("name").asText());
            copy(tool, "description", function, "description");
            function.set("parameters", tool.has("input_schema") ? tool.get("input_schema") : nodes.objectNode().put("type", "object"));
        });
    }

    private void toolChoice(JsonNode choice, ObjectNode openAi) {
        switch (choice.path("type").asText()) {
            case "auto" -> openAi.put("tool_choice", "auto");
            case "any" -> openAi.put("tool_choice", "required");
            case "none" -> openAi.put("tool_choice", "none");
            case "tool" -> openAi.putObject("tool_choice").put("type", "function").putObject("function")
                    .put("name", choice.path("name").asText());
            default -> {
            }
        }
    }

    private String textOf(JsonNode content) {
        if (content.isTextual()) {
            return content.asText();
        }
        List<String> texts = StreamSupport.stream(content.spliterator(), false)
                .filter(block -> "text".equals(block.path("type").asText()))
                .map(block -> block.path("text").asText())
                .toList();
        return texts.stream().collect(Collectors.joining("\n"));
    }

    private void copy(JsonNode from, String field, ObjectNode to, String target) {
        if (from.has(field) && !from.get(field).isNull()) {
            to.set(target, from.get(field));
        }
    }
}
