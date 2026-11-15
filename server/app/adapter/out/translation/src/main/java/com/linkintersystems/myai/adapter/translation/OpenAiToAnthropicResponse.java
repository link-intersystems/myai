package com.linkintersystems.myai.adapter.translation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;

final class OpenAiToAnthropicResponse {

    private final JsonNodeFactory nodes = JsonNodeFactory.instance;

    ObjectNode convert(JsonNode openAi) {
        JsonNode choice = openAi.path("choices").path(0);
        JsonNode message = choice.path("message");
        ObjectNode anthropic = nodes.objectNode().put("id", "msg_" + openAi.path("id").asText("myai"))
                .put("type", "message").put("role", "assistant").put("model", openAi.path("model").asText(""));
        ArrayNode content = anthropic.putArray("content");
        String text = message.path("content").asText("");
        if (!text.isEmpty()) {
            content.addObject().put("type", "text").put("text", text);
        }
        message.path("tool_calls").forEach(call -> content.addObject().put("type", "tool_use").put("id", call.path("id").asText())
                .put("name", call.path("function").path("name").asText())
                .set("input", arguments(call.path("function").path("arguments").asText("{}"))));
        anthropic.put("stop_reason", new StopReasons().toAnthropic(choice.path("finish_reason").asText("stop")));
        anthropic.putNull("stop_sequence");
        anthropic.putObject("usage").put("input_tokens", openAi.path("usage").path("prompt_tokens").asLong())
                .put("output_tokens", openAi.path("usage").path("completion_tokens").asLong());
        return anthropic;
    }

    private JsonNode arguments(String json) {
        try {
            JsonNode parsed = new ObjectMapper().readTree(json);
            return parsed != null && parsed.isObject() ? parsed : nodes.objectNode();
        } catch (IOException e) {
            return nodes.objectNode();
        }
    }
}
