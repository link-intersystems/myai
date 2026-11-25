package com.linkintersystems.myai.plugins.agentsupport;

import com.fasterxml.jackson.databind.JsonNode;
import com.linkintersystems.myai.plugin.api.Message;
import com.linkintersystems.myai.plugin.api.Part;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class OpenAiResponses implements ApiFormat {

    private static final String COMPLETED = "response.completed";

    private final Json json = new Json();

    @Override
    public boolean handles(String path) {
        return new RequestPath(path).is("/v1/responses");
    }

    @Override
    public List<Message> requestMessages(JsonNode request) {
        List<Message> messages = new ArrayList<>();
        String instructions = json.text(request.path("instructions"));
        if (!instructions.isEmpty()) {
            messages.add(new Message("system", List.of(new Part.Text(instructions))));
        }
        JsonNode input = request.path("input");
        if (input.isTextual()) {
            messages.add(new Message("user", List.of(new Part.Text(input.asText()))));
        }
        input.forEach(item -> messages.add(messageOf(item)));
        return messages;
    }

    @Override
    public List<Message> answer(JsonNode response) {
        List<Message> messages = new ArrayList<>();
        response.path("output").forEach(item -> messages.add(messageOf(item)));
        return messages;
    }

    @Override
    public List<Message> streamedAnswer(List<SseEvent> events) {
        Optional<JsonNode> completed = completedResponse(events);
        if (completed.isPresent()) {
            return answer(completed.get());
        }
        StringBuilder text = new StringBuilder();
        events.stream().filter(event -> event.name().equals("response.output_text.delta"))
                .forEach(event -> text.append(json.parse(event.data()).path("delta").asText("")));
        return text.isEmpty() ? List.of() : List.of(new Message("assistant", List.of(new Part.Text(text.toString()))));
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
        return completedResponse(events).map(this::usage).orElse(Map.of());
    }

    private Optional<JsonNode> completedResponse(List<SseEvent> events) {
        return events.stream()
                .map(event -> json.parse(event.data()))
                .filter(data -> data.path("type").asText().equals(COMPLETED))
                .map(data -> data.path("response"))
                .reduce((first, second) -> second);
    }

    private Message messageOf(JsonNode item) {
        String type = item.path("type").asText("message");
        return switch (type) {
            case "message" -> new Message(item.path("role").asText("user"), contentOf(item.path("content")));
            case "function_call" -> new Message("assistant", List.of(new Part.ToolCall(item.path("call_id").asText(),
                    item.path("name").asText(), item.path("arguments").asText())));
            case "function_call_output" -> new Message("tool", List.of(new Part.ToolResult(item.path("call_id").asText(),
                    json.text(item.path("output")), false)));
            default -> new Message(item.path("role").asText("assistant"), List.of(new Part.Unknown(type, item.toString())));
        };
    }

    private List<Part> contentOf(JsonNode content) {
        if (content.isTextual()) {
            return List.of(new Part.Text(content.asText()));
        }
        List<Part> parts = new ArrayList<>();
        content.forEach(part -> parts.add(part.has("text")
                ? new Part.Text(part.path("text").asText())
                : new Part.Unknown(part.path("type").asText(), part.toString())));
        return parts;
    }
}
