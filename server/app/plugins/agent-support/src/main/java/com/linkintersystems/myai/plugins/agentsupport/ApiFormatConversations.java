package com.linkintersystems.myai.plugins.agentsupport;

import com.fasterxml.jackson.databind.JsonNode;
import com.linkintersystems.myai.plugin.api.AgentExchange;
import com.linkintersystems.myai.plugin.api.Conversation;
import com.linkintersystems.myai.plugin.api.ConversationExtractor;
import com.linkintersystems.myai.plugin.api.Message;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ApiFormatConversations implements ConversationExtractor {

    private static final List<ApiFormat> FORMATS = List.of(new AnthropicMessages(), new OpenAiChatCompletions(),
            new OpenAiResponses());

    private final Json json = new Json();

    @Override
    public Conversation extract(AgentExchange exchange) {
        Objects.requireNonNull(exchange, "exchange");
        return formatOf(exchange.request().path())
                .map(format -> conversation(format, exchange))
                .orElse(Conversation.EMPTY);
    }

    private Optional<ApiFormat> formatOf(String path) {
        return FORMATS.stream().filter(format -> format.handles(path)).findFirst();
    }

    private Conversation conversation(ApiFormat format, AgentExchange exchange) {
        List<Message> messages = new ArrayList<>(format.requestMessages(json.parse(exchange.request().body())));
        Map<String, String> metadata = new LinkedHashMap<>();
        SseStream stream = new SseStream(exchange.response());
        if (stream.isStream()) {
            messages.addAll(format.streamedAnswer(stream.events()));
            metadata.putAll(format.streamedUsage(stream.events()));
        } else {
            JsonNode response = json.parse(exchange.response());
            messages.addAll(format.answer(response));
            metadata.putAll(format.usage(response));
        }
        return new Conversation(messages, metadata);
    }
}
