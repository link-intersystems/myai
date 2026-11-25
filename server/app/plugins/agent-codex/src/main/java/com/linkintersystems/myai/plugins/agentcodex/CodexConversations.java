package com.linkintersystems.myai.plugins.agentcodex;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.plugin.api.AgentExchange;
import com.linkintersystems.myai.plugin.api.Conversation;
import com.linkintersystems.myai.plugin.api.ConversationExtractor;
import com.linkintersystems.myai.plugins.agentsupport.ApiFormatConversations;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

final class CodexConversations implements ConversationExtractor {

    private static final Map<String, String> TURN_METADATA = Map.of("turn_id", "turn", "agent_name", "agent",
            "sandbox_mode", "sandbox mode");

    private final ApiFormatConversations formats = new ApiFormatConversations();

    @Override
    public Conversation extract(AgentExchange exchange) {
        Objects.requireNonNull(exchange, "exchange");
        Conversation conversation = formats.extract(exchange);
        Map<String, String> metadata = new LinkedHashMap<>(conversation.metadata());
        exchange.request().header(CodexSupport.TURN_METADATA_HEADER).map(this::parsed)
                .ifPresent(turn -> TURN_METADATA.forEach((field, key) -> {
                    JsonNode value = turn.path(field);
                    if (value.isValueNode() && !value.asText().isEmpty()) {
                        metadata.put(key, value.asText());
                    }
                }));
        return new Conversation(conversation.messages(), metadata);
    }

    private JsonNode parsed(String header) {
        try {
            return new ObjectMapper().readTree(header);
        } catch (JsonProcessingException e) {
            return new ObjectMapper().createObjectNode();
        }
    }
}
