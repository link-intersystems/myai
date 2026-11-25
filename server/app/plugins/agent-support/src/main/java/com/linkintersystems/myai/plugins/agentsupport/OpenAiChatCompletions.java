package com.linkintersystems.myai.plugins.agentsupport;

import com.fasterxml.jackson.databind.JsonNode;
import com.linkintersystems.myai.plugin.api.Message;
import com.linkintersystems.myai.plugin.api.Part;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

final class OpenAiChatCompletions implements ApiFormat {

    private final Json json = new Json();

    @Override
    public boolean handles(String path) {
        return new RequestPath(path).is("/v1/chat/completions");
    }

    @Override
    public List<Message> requestMessages(JsonNode request) {
        List<Message> messages = new ArrayList<>();
        request.path("messages").forEach(message -> messages.add(messageOf(message)));
        return messages;
    }

    @Override
    public List<Message> answer(JsonNode response) {
        JsonNode message = response.path("choices").path(0).path("message");
        return message.isMissingNode() ? List.of() : List.of(messageOf(message));
    }

    @Override
    public List<Message> streamedAnswer(List<SseEvent> events) {
        StringBuilder text = new StringBuilder();
        Map<Integer, StreamedToolCall> calls = new TreeMap<>();
        for (SseEvent event : events) {
            JsonNode delta = json.parse(event.data()).path("choices").path(0).path("delta");
            text.append(delta.path("content").asText(""));
            delta.path("tool_calls").forEach(call ->
                    calls.computeIfAbsent(call.path("index").asInt(), index -> new StreamedToolCall()).append(call));
        }
        List<Part> parts = new ArrayList<>();
        if (!text.isEmpty()) {
            parts.add(new Part.Text(text.toString()));
        }
        calls.values().forEach(call -> parts.add(call.part()));
        return parts.isEmpty() ? List.of() : List.of(new Message("assistant", parts));
    }

    @Override
    public Map<String, String> usage(JsonNode response) {
        return new Usage().model(response.path("model"))
                .inputTokens(response.path("usage").path("prompt_tokens"))
                .outputTokens(response.path("usage").path("completion_tokens"))
                .values();
    }

    @Override
    public Map<String, String> streamedUsage(List<SseEvent> events) {
        Usage usage = new Usage();
        for (SseEvent event : events) {
            JsonNode chunk = json.parse(event.data());
            usage.model(chunk.path("model"))
                    .inputTokens(chunk.path("usage").path("prompt_tokens"))
                    .outputTokens(chunk.path("usage").path("completion_tokens"));
        }
        return usage.values();
    }

    private Message messageOf(JsonNode message) {
        String role = message.path("role").asText("user");
        List<Part> parts = new ArrayList<>();
        if (role.equals("tool")) {
            parts.add(new Part.ToolResult(message.path("tool_call_id").asText(), json.text(message.path("content")), false));
        } else {
            parts.addAll(contentOf(message.path("content")));
        }
        message.path("tool_calls").forEach(call -> parts.add(new Part.ToolCall(call.path("id").asText(),
                call.path("function").path("name").asText(), call.path("function").path("arguments").asText())));
        return new Message(role, parts);
    }

    private List<Part> contentOf(JsonNode content) {
        if (content.isTextual()) {
            return List.of(new Part.Text(content.asText()));
        }
        List<Part> parts = new ArrayList<>();
        content.forEach(part -> parts.add(part.path("type").asText().equals("text")
                ? new Part.Text(part.path("text").asText())
                : new Part.Unknown(part.path("type").asText(), part.toString())));
        return parts;
    }

    private static final class StreamedToolCall {

        private String id = "";
        private String name = "";
        private final StringBuilder arguments = new StringBuilder();

        private void append(JsonNode call) {
            id = call.path("id").asText(id);
            name = call.path("function").path("name").asText(name);
            arguments.append(call.path("function").path("arguments").asText(""));
        }

        private Part part() {
            return new Part.ToolCall(id, name, arguments.toString());
        }
    }
}
