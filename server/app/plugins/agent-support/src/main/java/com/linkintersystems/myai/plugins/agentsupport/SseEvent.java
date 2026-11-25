package com.linkintersystems.myai.plugins.agentsupport;

import java.util.Objects;

record SseEvent(String name, String data) {

    SseEvent {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(data, "data");
    }
}
