package com.linkintersystems.myai.plugin.api;

public interface ManagedLlmServiceType extends LlmServiceType {

    ContainerSpec containerSpec(LlmServiceConfig config);

    default boolean needsLlmDevices() {
        return true;
    }
}
