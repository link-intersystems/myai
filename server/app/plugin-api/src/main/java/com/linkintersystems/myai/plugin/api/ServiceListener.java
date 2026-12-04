package com.linkintersystems.myai.plugin.api;

public interface ServiceListener {

    default void created(LlmServiceConfig service) {
    }

    default void changed(LlmServiceConfig service) {
    }

    default void started(LlmServiceConfig service) {
    }

    default void ready(LlmServiceConfig service, ServiceConnection connection) {
    }

    default void stopped(LlmServiceConfig service) {
    }

    default void removed(LlmServiceConfig service) {
    }
}
