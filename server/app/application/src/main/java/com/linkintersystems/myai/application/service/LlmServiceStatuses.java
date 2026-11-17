package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.service.InactiveExternalServices;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.port.in.service.LlmServiceState;
import com.linkintersystems.myai.port.in.service.LlmServiceStatus;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.http.ServiceReadinessPort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class LlmServiceStatuses {

    private final LlmServiceTypes types;
    private final LlmServiceConfigs configs;
    private final RouterClients routerClients;
    private final ServiceReadinessPort readiness;
    private final ImageUpdates imageUpdates;
    private final InactiveExternalServices inactive;

    LlmServiceStatuses(LlmServiceTypes types, LlmServiceConfigs configs, RouterClients routerClients,
            ServiceReadinessPort readiness, ImageUpdates imageUpdates, InactiveExternalServices inactive) {
        this.types = Objects.requireNonNull(types, "types");
        this.configs = Objects.requireNonNull(configs, "configs");
        this.routerClients = Objects.requireNonNull(routerClients, "routerClients");
        this.readiness = Objects.requireNonNull(readiness, "readiness");
        this.imageUpdates = Objects.requireNonNull(imageUpdates, "imageUpdates");
        this.inactive = Objects.requireNonNull(inactive, "inactive");
    }

    LlmServiceStatus statusOf(LlmService service, Optional<ManagedContainer> container, List<LlmDevice> found) {
        Optional<ProvidedLlmServiceType> type = types.find(service.type());
        if (type.isPresent() && !(type.get().type() instanceof ManagedLlmServiceType)) {
            return new LlmServiceStatus(inactive.isActive(service.id()) ? LlmServiceState.NOT_MANAGED : LlmServiceState.DEACTIVATED, false);
        }
        boolean running = container.filter(ManagedContainer::isRunning).isPresent();
        return new LlmServiceStatus(running ? runningState(container.get()) : LlmServiceState.STOPPED,
                running && type.isPresent() && isOutdated(container.get(), service, type.get(), found),
                isUpdateable(service, container, found));
    }

    private boolean isUpdateable(LlmService service, Optional<ManagedContainer> container, List<LlmDevice> found) {
        return new ServiceImages(types, configs).of(service, found).filter(image -> imageUpdates.isUpdateable(image, container)).isPresent();
    }

    private LlmServiceState runningState(ManagedContainer container) {
        return readiness.answers(container.address()) ? LlmServiceState.RUNNING : LlmServiceState.STARTING;
    }

    String fingerprintOf(LlmService service, ManagedLlmServiceType type, List<LlmDevice> found) {
        LlmServiceConfig config = configs.forContainer(service, found);
        return new ContainerSpecFingerprint().of(routerClients.withRouterAccess(type.containerSpec(config), type, config),
                service.name().hostName().stream().toList());
    }

    private boolean isOutdated(ManagedContainer container, LlmService service, ProvidedLlmServiceType type,
            List<LlmDevice> found) {
        return !container.fingerprint().equals(fingerprintOf(service, (ManagedLlmServiceType) type.type(), found));
    }
}
