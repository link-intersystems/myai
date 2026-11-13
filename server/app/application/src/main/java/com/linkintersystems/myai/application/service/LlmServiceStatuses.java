package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.port.in.service.LlmServiceState;
import com.linkintersystems.myai.port.in.service.LlmServiceStatus;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class LlmServiceStatuses {

    private final LlmServiceTypes types;
    private final LlmServiceConfigs configs;

    LlmServiceStatuses(LlmServiceTypes types, LlmServiceConfigs configs) {
        this.types = Objects.requireNonNull(types, "types");
        this.configs = Objects.requireNonNull(configs, "configs");
    }

    LlmServiceStatus statusOf(LlmService service, Optional<ManagedContainer> container, List<LlmDevice> found) {
        Optional<ProvidedLlmServiceType> type = types.find(service.type());
        if (type.isPresent() && !(type.get().type() instanceof ManagedLlmServiceType)) {
            return new LlmServiceStatus(LlmServiceState.NOT_MANAGED, false);
        }
        boolean running = container.filter(ManagedContainer::isRunning).isPresent();
        return new LlmServiceStatus(running ? LlmServiceState.RUNNING : LlmServiceState.STOPPED,
                running && type.isPresent() && isOutdated(container.get(), service, type.get(), found));
    }

    String fingerprintOf(LlmService service, ManagedLlmServiceType type, List<LlmDevice> found) {
        return new ContainerSpecFingerprint().of(type.containerSpec(configs.forContainer(service, found)));
    }

    private boolean isOutdated(ManagedContainer container, LlmService service, ProvidedLlmServiceType type,
            List<LlmDevice> found) {
        return !container.fingerprint().equals(fingerprintOf(service, (ManagedLlmServiceType) type.type(), found));
    }
}
