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

final class OpenAiToAnthropicStream implements StreamTranslation {

    private static final String DATA = "data:";
    private static final int NO_BLOCK = -1;

    private final OutputStream client;
    private final ObjectMapper json = new ObjectMapper();
    private final Map<Integer, Integer> blockOfToolCall = new HashMap<>();
    private boolean started;
    private boolean finished;
    private int openBlock = NO_BLOCK;
    private boolean openBlockIsText;
    private int nextBlock;
    private String stopReason = "end_turn";
    private long inputTokens;
    private long outputTokens;

    OpenAiToAnthropicStream(OutputStream client) {
        this.client = Objects.requireNonNull(client, "client");
    }

    @Override
    public void line(String line) throws IOException {
        if (!line.startsWith(DATA) || finished) {
            return;
        }
        String payload = line.substring(DATA.length()).strip();
        if (payload.equals("[DONE]")) {
            finish();
            return;
        }
        chunk(json.readTree(payload));
    }

    @Override
    public void finish() throws IOException {
        if (finished) {
            return;
        }
        finished = true;
        start(null);
        closeOpenBlock();
        ObjectNode delta = json.createObjectNode().put("type", "message_delta");
        delta.putObject("delta").put("stop_reason", stopReason).putNull("stop_sequence");
        delta.putObject("usage").put("output_tokens", outputTokens);
        emit("message_delta", delta);
        emit("message_stop", json.createObjectNode().put("type", "message_stop"));
    }

    private void chunk(JsonNode chunk) throws IOException {
        start(chunk);
        usage(chunk.path("usage"));
        JsonNode choice = chunk.path("choices").path(0);
        JsonNode delta = choice.path("delta");
        String text = delta.path("content").asText("");
        if (!text.isEmpty()) {
            text(text);
        }
        for (JsonNode call : delta.path("tool_calls")) {
            toolCall(call);
        }
        if (choice.hasNonNull("finish_reason")) {
            stopReason = new StopReasons().toAnthropic(choice.path("finish_reason").asText());
        }
    }

    private void start(JsonNode chunk) throws IOException {
        if (started) {
            return;
        }
        started = true;
        ObjectNode start = json.createObjectNode().put("type", "message_start");
        ObjectNode message = start.putObject("message")
                .put("id", "msg_" + (chunk == null ? "myai" : chunk.path("id").asText("myai")))
                .put("type", "message").put("role", "assistant").put("model", chunk == null ? "" : chunk.path("model").asText(""));
        message.putArray("content");
        message.putNull("stop_reason");
        message.putNull("stop_sequence");
        message.putObject("usage").put("input_tokens", inputTokens).put("output_tokens", 0);
        emit("message_start", start);
    }

    private void text(String text) throws IOException {
        if (openBlock == NO_BLOCK || !openBlockIsText) {
            closeOpenBlock();
            openBlock(true, json.createObjectNode().put("type", "text").put("text", ""));
        }
        ObjectNode delta = json.createObjectNode().put("type", "content_block_delta").put("index", openBlock);
        delta.putObject("delta").put("type", "text_delta").put("text", text);
        emit("content_block_delta", delta);
    }

    private void toolCall(JsonNode call) throws IOException {
        int index = call.path("index").asInt(0);
        if (!blockOfToolCall.containsKey(index)) {
            closeOpenBlock();
            ObjectNode toolUse = json.createObjectNode().put("type", "tool_use").put("id", call.path("id").asText("call_" + index))
                    .put("name", call.path("function").path("name").asText(""));
            toolUse.putObject("input");
            blockOfToolCall.put(index, openBlock(false, toolUse));
        }
        String arguments = call.path("function").path("arguments").asText("");
        if (!arguments.isEmpty()) {
            ObjectNode delta = json.createObjectNode().put("type", "content_block_delta").put("index", blockOfToolCall.get(index));
            delta.putObject("delta").put("type", "input_json_delta").put("partial_json", arguments);
            emit("content_block_delta", delta);
        }
    }

    private int openBlock(boolean text, ObjectNode contentBlock) throws IOException {
        openBlock = nextBlock++;
        openBlockIsText = text;
        ObjectNode start = json.createObjectNode().put("type", "content_block_start").put("index", openBlock);
        start.set("content_block", contentBlock);
        emit("content_block_start", start);
        return openBlock;
    }

    private void closeOpenBlock() throws IOException {
        if (openBlock != NO_BLOCK) {
            emit("content_block_stop", json.createObjectNode().put("type", "content_block_stop").put("index", openBlock));
            openBlock = NO_BLOCK;
        }
    }

    private void usage(JsonNode usage) {
        if (usage.isObject()) {
            inputTokens = usage.path("prompt_tokens").asLong(inputTokens);
            outputTokens = usage.path("completion_tokens").asLong(outputTokens);
        }
    }

    private void emit(String event, ObjectNode data) throws IOException {
        client.write(("event: " + event + "\ndata: " + data + "\n\n").getBytes(StandardCharsets.UTF_8));
        client.flush();
    }
}
