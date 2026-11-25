package com.linkintersystems.myai.plugin.api;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record Conversation(List<Message> messages, Map<String, String> metadata) {

    public static final Conversation EMPTY = new Conversation(List.of(), Map.of());

    public Conversation {
        messages = List.copyOf(Objects.requireNonNull(messages, "messages"));
        metadata = Map.copyOf(Objects.requireNonNull(metadata, "metadata"));
    }
}
