package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.ConflictingService;
import com.linkintersystems.myai.port.in.service.LlmServiceCannotStartException;
import com.linkintersystems.myai.port.in.service.LlmServiceLifecyclePort;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.in.service.StartOutcome;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class LlmServiceLifecyclePortImplementor implements LlmServiceLifecyclePort {

    private final LlmServiceRepositoryPort repository;
    private final LlmServiceTypes types;
    private final ListLlmDevicesPort devices;
    private final SecretStorePort secrets;
    private final ContainerRuntimePort runtime;

    public LlmServiceLifecyclePortImplementor(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.types = Objects.requireNonNull(types, "types");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
    }

    @Override
    public synchronized StartOutcome start(LlmServiceId id, ConflictResolution resolution) {
        Objects.requireNonNull(resolution, "resolution");
        LlmService service = service(id);
        ManagedLlmServiceType type = managedTypeOf(service);
        List<LlmDevice> found = devices.devices();
        requireAllDevicesFound(service, found);
        List<ConflictingService> conflicts = conflictsOf(service);
        if (!conflicts.isEmpty() && resolution == ConflictResolution.ASK) {
            return new StartOutcome.DeviceConflict(conflicts);
        }
        if (resolution == ConflictResolution.STOP_CONFLICTING) {
            conflicts.forEach(conflict -> stop(conflict.id()));
        }
        runtime.start(currentContainer(service, type, found));
        return new StartOutcome.Started();
    }

    @Override
    public synchronized void stop(LlmServiceId id) {
        new ServiceContainers(runtime).of(service(id).id())
                .filter(ManagedContainer::isRunning)
                .ifPresent(runtime::stop);
    }

    @Override
    public synchronized void restart(LlmServiceId id) {
        stop(id);
        start(id, ConflictResolution.START_ANYWAY);
    }

    private LlmService service(LlmServiceId id) {
        Objects.requireNonNull(id, "id");
        return repository.find(id).orElseThrow(() -> new LlmServiceNotFoundException(id));
    }

    private ManagedLlmServiceType managedTypeOf(LlmService service) {
        ProvidedLlmServiceType type = types.find(service.type()).orElseThrow(() -> new LlmServiceCannotStartException(
                "No plugin provides the type " + service.type() + " of " + service.name()));
        if (!(type.type() instanceof ManagedLlmServiceType managed)) {
            throw new LlmServiceCannotStartException(service.name() + " is not run by myai");
        }
        return managed;
    }

    private void requireAllDevicesFound(LlmService service, List<LlmDevice> found) {
        if (service.devices().hasMissingDevices(found)) {
            throw new LlmServiceCannotStartException(service.name() + " has a missing LLM device");
        }
    }

    private List<ConflictingService> conflictsOf(LlmService starting) {
        List<ManagedContainer> containers = runtime.containers();
        return repository.findAll().stream()
                .filter(other -> !other.id().equals(starting.id()))
                .filter(other -> isRunning(other, containers))
                .map(other -> new ConflictingService(other.id(), other.name(), starting.devices().sharedWith(other.devices())))
                .filter(conflict -> !conflict.sharedDevices().isEmpty())
                .toList();
    }

    private boolean isRunning(LlmService service, List<ManagedContainer> containers) {
        return new ServiceContainers(runtime).of(service.id(), containers).filter(ManagedContainer::isRunning).isPresent();
    }

    private ManagedContainer currentContainer(LlmService service, ManagedLlmServiceType type, List<LlmDevice> found) {
        LlmServiceConfigs configs = new LlmServiceConfigs(secrets);
        ContainerSpec spec = type.containerSpec(configs.forContainer(service, found));
        String fingerprint = new ContainerSpecFingerprint().of(spec);
        Optional<ManagedContainer> existing = new ServiceContainers(runtime).of(service.id());
        if (existing.filter(container -> container.fingerprint().equals(fingerprint)).isPresent()) {
            return existing.get();
        }
        new ServiceContainers(runtime).removeIfPresent(service.id());
        return runtime.create(service.id(), fingerprint, spec);
    }
}
