package com.linkintersystems.myai.plugins.agentsupport;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class SseStream {

    private final String content;

    SseStream(byte[] content) {
        this.content = new String(Objects.requireNonNull(content, "content"), StandardCharsets.UTF_8);
    }

    boolean isStream() {
        String start = content.stripLeading();
        return start.startsWith("event:") || start.startsWith("data:");
    }

    List<SseEvent> events() {
        List<SseEvent> events = new ArrayList<>();
        for (String block : content.replace("\r\n", "\n").split("\n\n")) {
            eventOf(block).ifPresent(events::add);
        }
        return events;
    }

    private Optional<SseEvent> eventOf(String block) {
        String name = "message";
        StringBuilder data = new StringBuilder();
        for (String line : block.split("\n")) {
            if (line.startsWith("event:")) {
                name = line.substring("event:".length()).strip();
            } else if (line.startsWith("data:")) {
                data.append(data.isEmpty() ? "" : "\n").append(line.substring("data:".length()).strip());
            }
        }
        return data.isEmpty() ? Optional.empty() : Optional.of(new SseEvent(name, data.toString()));
    }
}
