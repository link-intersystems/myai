package com.linkintersystems.myai.adapter.translation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

final class AnthropicToOpenAiResponse {

    private final JsonNodeFactory nodes = JsonNodeFactory.instance;

    ObjectNode convert(JsonNode anthropic, long created) {
        ObjectNode openAi = nodes.objectNode().put("id", "chatcmpl-" + anthropic.path("id").asText("myai"))
                .put("object", "chat.completion").put("created", created).put("model", anthropic.path("model").asText(""));
        ObjectNode choice = openAi.putArray("choices").addObject().put("index", 0);
        ObjectNode message = choice.putObject("message").put("role", "assistant");
        StringBuilder text = new StringBuilder();
        ArrayNode calls = nodes.arrayNode();
        anthropic.path("content").forEach(block -> {
            switch (block.path("type").asText()) {
                case "text" -> text.append(block.path("text").asText());
                case "tool_use" -> calls.addObject().put("id", block.path("id").asText()).put("type", "function")
                        .putObject("function").put("name", block.path("name").asText())
                        .put("arguments", block.path("input").toString());
                default -> {
                }
            }
        });
        message.put("content", text.isEmpty() && !calls.isEmpty() ? null : text.toString());
        if (!calls.isEmpty()) {
            message.set("tool_calls", calls);
        }
        choice.put("finish_reason", new StopReasons().toOpenAi(anthropic.path("stop_reason").asText("end_turn")));
        long input = anthropic.path("usage").path("input_tokens").asLong();
        long output = anthropic.path("usage").path("output_tokens").asLong();
        openAi.putObject("usage").put("prompt_tokens", input).put("completion_tokens", output).put("total_tokens", input + output);
        return openAi;
    }
}
