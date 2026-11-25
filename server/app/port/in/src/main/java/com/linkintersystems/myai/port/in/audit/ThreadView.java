package com.linkintersystems.myai.port.in.audit;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record ThreadView(int number, Optional<String> clientThreadId, List<MessageView> messages,
        Map<String, String> metadata, List<RequestView> requests, Optional<ExchangeView> latest) {

    public ThreadView {
        Objects.requireNonNull(clientThreadId, "clientThreadId");
        messages = List.copyOf(Objects.requireNonNull(messages, "messages"));
        metadata = Map.copyOf(Objects.requireNonNull(metadata, "metadata"));
        requests = List.copyOf(Objects.requireNonNull(requests, "requests"));
        Objects.requireNonNull(latest, "latest");
    }
}
