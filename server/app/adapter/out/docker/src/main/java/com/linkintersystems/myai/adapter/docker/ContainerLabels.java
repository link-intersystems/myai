package com.linkintersystems.myai.adapter.docker;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.port.out.container.ContainerState;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

final class ContainerLabels {

    static final String MANAGED = "com.linkintersystems.myai.managed";
    static final String SERVICE = "com.linkintersystems.myai.service";
    static final String FINGERPRINT = "com.linkintersystems.myai.fingerprint";
    static final String STOP_TIMEOUT = "com.linkintersystems.myai.stop-timeout-seconds";
    static final String API_PORT = "com.linkintersystems.myai.api-port";
    private static final String NAME_PREFIX = "myai-";

    Map<String, String> of(LlmServiceId service, String fingerprint, ContainerSpec spec) {
        return Map.of(MANAGED, "true", SERVICE, service.value(), FINGERPRINT, fingerprint,
                STOP_TIMEOUT, String.valueOf(spec.stopTimeout().toSeconds()), API_PORT, String.valueOf(spec.apiPort()));
    }

    String containerName(LlmServiceId service) {
        return NAME_PREFIX + service.value();
    }

    Optional<ManagedContainer> container(String containerId, Map<String, String> labels, boolean running) {
        if (!"true".equals(labels.get(MANAGED)) || labels.get(SERVICE) == null || labels.get(FINGERPRINT) == null) {
            return Optional.empty();
        }
        LlmServiceId service = new LlmServiceId(labels.get(SERVICE));
        Duration stopTimeout = Duration.ofSeconds(Long.parseLong(labels.getOrDefault(STOP_TIMEOUT, "10")));
        URI address = URI.create("http://" + containerName(service) + ":" + labels.getOrDefault(API_PORT, "80"));
        return Optional.of(new ManagedContainer(containerId, service, labels.get(FINGERPRINT), stopTimeout, address,
                running ? ContainerState.RUNNING : ContainerState.STOPPED));
    }
}
