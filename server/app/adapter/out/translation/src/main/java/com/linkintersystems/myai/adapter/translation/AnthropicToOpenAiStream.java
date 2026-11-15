package com.linkintersystems.myai.adapter.translation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

final class AnthropicToOpenAiStream implements StreamTranslation {

    private static final String DATA = "data:";

    private final OutputStream client;
    private final long created;
    private final ObjectMapper json = new ObjectMapper();
    private final Map<Integer, Integer> toolCallOfBlock = new HashMap<>();
    private String id = "chatcmpl-myai";
    private String model = "";
    private long inputTokens;
    private boolean finished;

    AnthropicToOpenAiStream(OutputStream client, long created) {
        this.client = Objects.requireNonNull(client, "client");
        this.created = created;
    }

    @Override
    public void line(String line) throws IOException {
        if (!line.startsWith(DATA) || finished) {
            return;
        }
        JsonNode event = json.readTree(line.substring(DATA.length()).strip());
        switch (event.path("type").asText()) {
            case "message_start" -> messageStart(event.path("message"));
            case "content_block_start" -> blockStart(event);
            case "content_block_delta" -> blockDelta(event);
            case "message_delta" -> messageDelta(event);
            case "message_stop" -> finish();
            case "error" -> error(event.path("error"));
            default -> {
            }
        }
    }

    @Override
    public void finish() throws IOException {
        if (finished) {
            return;
        }
        finished = true;
        write("data: [DONE]\n\n");
    }

    private void messageStart(JsonNode message) throws IOException {
        id = "chatcmpl-" + message.path("id").asText("myai");
        model = message.path("model").asText("");
        inputTokens = message.path("usage").path("input_tokens").asLong();
        ObjectNode chunk = chunk();
        delta(chunk).put("role", "assistant").put("content", "");
        emit(chunk);
    }

    private void blockStart(JsonNode event) throws IOException {
        JsonNode block = event.path("content_block");
        if (!"tool_use".equals(block.path("type").asText())) {
            return;
        }
        int toolCall = toolCallOfBlock.size();
        toolCallOfBlock.put(event.path("index").asInt(), toolCall);
        ObjectNode chunk = chunk();
        ObjectNode call = delta(chunk).putArray("tool_calls").addObject().put("index", toolCall)
                .put("id", block.path("id").asText()).put("type", "function");
        call.putObject("function").put("name", block.path("name").asText()).put("arguments", "");
        emit(chunk);
    }

    private void blockDelta(JsonNode event) throws IOException {
        JsonNode delta = event.path("delta");
        ObjectNode chunk = chunk();
        switch (delta.path("type").asText()) {
            case "text_delta" -> delta(chunk).put("content", delta.path("text").asText());
            case "input_json_delta" -> delta(chunk).putArray("tool_calls").addObject()
                    .put("index", toolCallOfBlock.getOrDefault(event.path("index").asInt(), 0))
                    .putObject("function").put("arguments", delta.path("partial_json").asText());
            default -> {
                return;
            }
        }
        emit(chunk);
    }

    private void messageDelta(JsonNode event) throws IOException {
        ObjectNode chunk = chunk();
        delta(chunk);
        ((ObjectNode) chunk.path("choices").path(0)).put("finish_reason",
                new StopReasons().toOpenAi(event.path("delta").path("stop_reason").asText("end_turn")));
        long output = event.path("usage").path("output_tokens").asLong();
        chunk.putObject("usage").put("prompt_tokens", inputTokens).put("completion_tokens", output)
                .put("total_tokens", inputTokens + output);
        emit(chunk);
    }

    private void error(JsonNode error) throws IOException {
        ObjectNode body = json.createObjectNode();
        body.putObject("error").put("message", error.path("message").asText()).put("type", error.path("type").asText("api_error"));
        write("data: " + body + "\n\n");
        finish();
    }

    private ObjectNode chunk() {
        ObjectNode chunk = json.createObjectNode().put("id", id).put("object", "chat.completion.chunk").put("created", created)
                .put("model", model);
        chunk.putArray("choices").addObject().put("index", 0).putNull("finish_reason");
        return chunk;
    }

    private ObjectNode delta(ObjectNode chunk) {
        return ((ObjectNode) chunk.path("choices").path(0)).putObject("delta");
    }

    private void emit(ObjectNode chunk) throws IOException {
        write("data: " + chunk + "\n\n");
    }

    private void write(String text) throws IOException {
        client.write(text.getBytes(StandardCharsets.UTF_8));
        client.flush();
    }
}
