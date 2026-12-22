package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceHostName;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.ConflictingService;
import com.linkintersystems.myai.port.in.service.LlmServiceCannotStartException;
import com.linkintersystems.myai.port.in.service.LlmServiceLifecyclePort;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.in.service.StartOutcome;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ImageBuildFailedException;
import com.linkintersystems.myai.port.out.container.ImagePullRejectedException;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRunStatePort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class LlmServiceLifecyclePortImplementor implements LlmServiceLifecyclePort {

    private final LlmServiceRepositoryPort repository;
    private final LlmServiceTypes types;
    private final ListLlmDevicesPort devices;
    private final SecretStorePort secrets;
    private final ContainerRuntimePort runtime;
    private final RouterClients routerClients;
    private final LlmServiceRunStatePort runState;
    private final RegistryCredentialStorePort registryCredentials;
    private final ServiceEvents events;
    private final ServiceStateChanges stateChanges;

    public LlmServiceLifecyclePortImplementor(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime,
            RouterClients routerClients, LlmServiceRunStatePort runState, RegistryCredentialStorePort registryCredentials,
            ServiceEvents events) {
        this(repository, types, devices, secrets, runtime, routerClients, runState, registryCredentials, events,
                ServiceStateChanges.NONE);
    }

    public LlmServiceLifecyclePortImplementor(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime,
            RouterClients routerClients, LlmServiceRunStatePort runState, RegistryCredentialStorePort registryCredentials,
            ServiceEvents events, ServiceStateChanges stateChanges) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.types = Objects.requireNonNull(types, "types");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.routerClients = Objects.requireNonNull(routerClients, "routerClients");
        this.runState = Objects.requireNonNull(runState, "runState");
        this.registryCredentials = Objects.requireNonNull(registryCredentials, "registryCredentials");
        this.events = Objects.requireNonNull(events, "events");
        this.stateChanges = Objects.requireNonNull(stateChanges, "stateChanges");
    }

    @Override
    public synchronized StartOutcome start(LlmServiceId id, ConflictResolution resolution) {
        Objects.requireNonNull(resolution, "resolution");
        LlmService stored = service(id);
        ManagedLlmServiceType type = managedTypeOf(stored);
        LlmService service = new LlmDeviceNeed(type).effective(stored);
        List<LlmDevice> found = devices.devices();
        requireAllDevicesFound(service, found);
        List<ConflictingService> sameUrlName = runningWithSameUrlName(service);
        if (!sameUrlName.isEmpty() && resolution == ConflictResolution.ASK) {
            return new StartOutcome.UrlNameConflict(sameUrlName);
        }
        sameUrlName.forEach(holder -> stop(holder.id()));
        List<ConflictingService> conflicts = conflictsOf(service, found);
        if (!conflicts.isEmpty() && asksAboutDevices(resolution)) {
            return new StartOutcome.DeviceConflict(conflicts);
        }
        if (resolution == ConflictResolution.STOP_CONFLICTING) {
            conflicts.forEach(conflict -> stop(conflict.id()));
        }
        startHandingOver(service.id(), currentContainer(service, type, found));
        runState.markRunning(service.id());
        events.started(service);
        return new StartOutcome.Started();
    }

    @Override
    public synchronized void stop(LlmServiceId id) {
        LlmService service = service(id);
        Optional<ManagedContainer> running = new ServiceContainers(runtime).of(service.id()).filter(ManagedContainer::isRunning);
        running.ifPresent(this::stopHandingOver);
        runState.markStopped(service.id());
        running.ifPresent(container -> events.stopped(service));
    }

    @Override
    public synchronized void restart(LlmServiceId id) {
        stop(id);
        start(id, ConflictResolution.START_ANYWAY);
    }

    private void startHandingOver(LlmServiceId id, ManagedContainer container) {
        stateChanges.changing(id);
        try {
            runtime.start(container);
        } finally {
            stateChanges.changed(id);
        }
    }

    private void stopHandingOver(ManagedContainer container) {
        stateChanges.changing(container.service());
        try {
            runtime.stop(container);
        } finally {
            stateChanges.changed(container.service());
        }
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
            throw new LlmServiceCannotStartException(service.name() + " has a missing device");
        }
    }

    private List<ConflictingService> runningWithSameUrlName(LlmService starting) {
        List<ManagedContainer> containers = runtime.containers();
        return repository.findAll().stream()
                .filter(starting::sharesUrlNameWith)
                .filter(other -> new ServiceContainers(runtime).isRunning(other.id(), containers))
                .map(other -> new ConflictingService(other.id(), other.name(), List.of()))
                .toList();
    }

    private boolean asksAboutDevices(ConflictResolution resolution) {
        return resolution == ConflictResolution.ASK || resolution == ConflictResolution.STOP_SAME_URL_NAME;
    }

    private List<ConflictingService> conflictsOf(LlmService starting, List<LlmDevice> found) {
        List<ManagedContainer> containers = runtime.containers();
        return repository.findAll().stream()
                .filter(other -> !other.id().equals(starting.id()))
                .filter(other -> isRunning(other, containers))
                .map(other -> new ConflictingService(other.id(), other.name(), sharedDevices(starting, other, found)))
                .filter(conflict -> !conflict.sharedDevices().isEmpty())
                .toList();
    }

    private List<LlmDevice> sharedDevices(LlmService starting, LlmService other, List<LlmDevice> found) {
        Set<LlmDeviceId> shared = starting.devices().sharedWith(other.devices());
        return found.stream().filter(device -> shared.contains(device.id())).toList();
    }

    private boolean isRunning(LlmService service, List<ManagedContainer> containers) {
        return new ServiceContainers(runtime).of(service.id(), containers).filter(ManagedContainer::isRunning).isPresent();
    }

    private ManagedContainer currentContainer(LlmService service, ManagedLlmServiceType type, List<LlmDevice> found) {
        LlmServiceConfigs configs = new LlmServiceConfigs(secrets);
        LlmServiceConfig config = configs.forContainer(service, found);
        ContainerSpec spec = routerClients.withRouterAccess(type.containerSpec(config), type, config);
        List<LlmServiceHostName> hostNames = service.name().hostName().stream().toList();
        String fingerprint = new ContainerSpecFingerprint().of(spec, hostNames);
        Optional<ManagedContainer> existing = new ServiceContainers(runtime).of(service.id());
        if (existing.filter(container -> container.fingerprint().equals(fingerprint)).isPresent()) {
            return existing.get();
        }
        new ServiceContainers(runtime).removeIfPresent(service.id());
        return created(service, hostNames, fingerprint, spec);
    }

    private ManagedContainer created(LlmService service, List<LlmServiceHostName> hostNames, String fingerprint, ContainerSpec spec) {
        Optional<RegistryCredential> pullCredential = new PullCredentials(registryCredentials).of(spec.image());
        try {
            return runtime.create(service.id(), hostNames, fingerprint, spec, pullCredential);
        } catch (ImagePullRejectedException e) {
            throw new LlmServiceCannotStartException(pullRefusal(e, pullCredential.isPresent()));
        } catch (ImageBuildFailedException e) {
            throw new LlmServiceCannotStartException(e.getMessage());
        }
    }

    private String pullRefusal(ImagePullRejectedException refusal, boolean credentialSent) {
        String pulling = "Pulling " + refusal.image() + " failed: the registry " + refusal.registry();
        return credentialSent ? pulling + " rejected the registry credential"
                : pulling + " needs a login; an admin can add a registry credential on the Secrets page";
    }
}
