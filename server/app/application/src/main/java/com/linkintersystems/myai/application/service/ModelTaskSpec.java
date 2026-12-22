package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.plugin.api.ContainerSpec;
import java.util.List;
import java.util.Objects;

final class ModelTaskSpec {

    private final ContainerSpec serviceSpec;

    ModelTaskSpec(ContainerSpec serviceSpec) {
        this.serviceSpec = Objects.requireNonNull(serviceSpec, "serviceSpec");
    }

    ContainerSpec running(List<String> command) {
        return new ContainerSpec(serviceSpec.image(), command, List.of(), serviceSpec.environment(), List.of(), List.of(),
                serviceSpec.volumes(), serviceSpec.hostMounts(), serviceSpec.shmSizeBytes(), false,
                serviceSpec.stopTimeout(), serviceSpec.apiPort(), serviceSpec.buildContext());
    }
}
