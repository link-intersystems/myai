package com.linkintersystems.myai.adapter.docker;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.container.ContainerState;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

final class ContainerLabels {

    static final String MANAGED = "com.linkintersystems.myai.managed";
    static final String SERVICE = "com.linkintersystems.myai.service";
    static final String FINGERPRINT = "com.linkintersystems.myai.fingerprint";
    static final String STOP_TIMEOUT = "com.linkintersystems.myai.stop-timeout-seconds";

    Map<String, String> of(LlmServiceId service, String fingerprint, Duration stopTimeout) {
        return Map.of(MANAGED, "true", SERVICE, service.value(), FINGERPRINT, fingerprint,
                STOP_TIMEOUT, String.valueOf(stopTimeout.toSeconds()));
    }

    Optional<ManagedContainer> container(String containerId, Map<String, String> labels, boolean running) {
        if (!"true".equals(labels.get(MANAGED)) || labels.get(SERVICE) == null || labels.get(FINGERPRINT) == null) {
            return Optional.empty();
        }
        Duration stopTimeout = Duration.ofSeconds(Long.parseLong(labels.getOrDefault(STOP_TIMEOUT, "10")));
        return Optional.of(new ManagedContainer(containerId, new LlmServiceId(labels.get(SERVICE)),
                labels.get(FINGERPRINT), stopTimeout, running ? ContainerState.RUNNING : ContainerState.STOPPED));
    }
}
