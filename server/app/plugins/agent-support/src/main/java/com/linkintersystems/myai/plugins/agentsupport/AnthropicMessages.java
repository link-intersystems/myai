package com.linkintersystems.myai.plugins.agentsupport;

import com.fasterxml.jackson.databind.JsonNode;
import com.linkintersystems.myai.plugin.api.Message;
import com.linkintersystems.myai.plugin.api.Part;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class AnthropicMessages implements ApiFormat {

    private final Json json = new Json();

    @Override
    public boolean handles(String path) {
        return new RequestPath(path).is("/v1/messages");
    }

    @Override
    public List<Message> requestMessages(JsonNode request) {
        List<Message> messages = new ArrayList<>();
        String system = json.text(request.path("system"));
        if (!system.isEmpty()) {
            messages.add(new Message("system", List.of(new Part.Text(system))));
        }
        request.path("messages").forEach(message -> messages.add(messageOf(message)));
        return messages;
    }

    @Override
    public List<Message> answer(JsonNode response) {
        if (!response.has("content")) {
            return List.of();
        }
        return List.of(new Message(response.path("role").asText("assistant"), partsOf(response.path("content"))));
    }

    @Override
    public List<Message> streamedAnswer(List<SseEvent> events) {
        Map<Integer, StreamedBlock> blocks = new TreeMap<>();
        for (SseEvent event : events) {
            JsonNode data = json.parse(event.data());
            switch (data.path("type").asText()) {
                case "content_block_start" -> blocks.put(data.path("index").asInt(), new StreamedBlock(data.path("content_block")));
                case "content_block_delta" -> {
                    StreamedBlock block = blocks.get(data.path("index").asInt());
                    if (block != null) {
                        block.append(data.path("delta"));
                    }
                }
                default -> {
                }
            }
        }
        if (blocks.isEmpty()) {
            return List.of();
        }
        return List.of(new Message("assistant", blocks.values().stream().map(StreamedBlock::part).toList()));
    }

    @Override
    public Map<String, String> usage(JsonNode response) {
        return new Usage().model(response.path("model"))
                .inputTokens(response.path("usage").path("input_tokens"))
                .outputTokens(response.path("usage").path("output_tokens"))
                .values();
    }

    @Override
    public Map<String, String> streamedUsage(List<SseEvent> events) {
        Usage usage = new Usage();
        for (SseEvent event : events) {
            JsonNode data = json.parse(event.data());
            switch (data.path("type").asText()) {
                case "message_start" -> usage.model(data.path("message").path("model"))
                        .inputTokens(data.path("message").path("usage").path("input_tokens"));
                case "message_delta" -> usage.outputTokens(data.path("usage").path("output_tokens"));
                default -> {
                }
            }
        }
        return usage.values();
    }

    private Message messageOf(JsonNode message) {
        return new Message(message.path("role").asText("user"), partsOf(message.path("content")));
    }

    private List<Part> partsOf(JsonNode content) {
        if (content.isTextual()) {
            return List.of(new Part.Text(content.asText()));
        }
        List<Part> parts = new ArrayList<>();
        content.forEach(block -> parts.add(partOf(block)));
        return parts;
    }

    private Part partOf(JsonNode block) {
        String type = block.path("type").asText();
        return switch (type) {
            case "text" -> new Part.Text(block.path("text").asText());
            case "tool_use" -> new Part.ToolCall(block.path("id").asText(), block.path("name").asText(),
                    json.compact(block.path("input")));
            case "tool_result" -> new Part.ToolResult(block.path("tool_use_id").asText(), json.text(block.path("content")),
                    block.path("is_error").asBoolean(false));
            default -> new Part.Unknown(type, block.toString());
        };
    }

    private final class StreamedBlock {

        private final JsonNode start;
        private final StringBuilder content = new StringBuilder();

        private StreamedBlock(JsonNode start) {
            this.start = start;
            content.append(start.path("text").asText(start.path("thinking").asText("")));
        }

        private void append(JsonNode delta) {
            content.append(delta.path("text").asText(delta.path("partial_json").asText(delta.path("thinking").asText(""))));
        }

        private Part part() {
            String type = start.path("type").asText();
            return switch (type) {
                case "text" -> new Part.Text(content.toString());
                case "tool_use" -> new Part.ToolCall(start.path("id").asText(), start.path("name").asText(), content.toString());
                default -> new Part.Unknown(type, content.toString());
            };
        }
    }
}
