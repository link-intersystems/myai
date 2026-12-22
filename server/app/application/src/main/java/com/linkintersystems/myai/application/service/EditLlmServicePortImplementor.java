package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.application.plugin.ServiceTasks;
import com.linkintersystems.myai.domain.device.AssignedDevice;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import com.linkintersystems.myai.domain.image.ImageReference;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceUrlName;
import com.linkintersystems.myai.domain.service.WebInterfaceName;
import com.linkintersystems.myai.domain.service.WebInterfaceSelection;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.DeviceChoice;
import com.linkintersystems.myai.port.in.service.EditLlmServicePort;
import com.linkintersystems.myai.port.in.service.EditOutcome;
import com.linkintersystems.myai.port.in.service.LlmServiceChanges;
import com.linkintersystems.myai.port.in.service.LlmServiceEditor;
import com.linkintersystems.myai.port.in.service.LlmServiceNotEditableException;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.in.service.WebInterfaceChoice;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.http.ServiceReadinessPort;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class EditLlmServicePortImplementor implements EditLlmServicePort {

    private final LlmServiceRepositoryPort repository;
    private final SecretStorePort secrets;
    private final LlmServiceTypes types;
    private final ListLlmDevicesPort devices;
    private final TemplateRenderingPort renderer;
    private final ContainerRuntimePort runtime;
    private final RouterClients routerClients;
    private final ServiceReadinessPort readiness;
    private final ImageUpdates imageUpdates;
    private final ExternalServiceActivationRepositoryPort activations;
    private final ServiceEvents events;
    private final ServicePageVariables pageVariables;

    public EditLlmServicePortImplementor(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            LlmServiceTypes types, ListLlmDevicesPort devices, TemplateRenderingPort renderer,
            ContainerRuntimePort runtime, RouterClients routerClients, ServiceReadinessPort readiness,
            ImageUpdates imageUpdates, ExternalServiceActivationRepositoryPort activations, ServiceEvents events) {
        this(repository, secrets, types, devices, renderer, runtime, routerClients, readiness, imageUpdates, activations,
                events, InstalledModelNames.NONE);
    }

    public EditLlmServicePortImplementor(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            LlmServiceTypes types, ListLlmDevicesPort devices, TemplateRenderingPort renderer,
            ContainerRuntimePort runtime, RouterClients routerClients, ServiceReadinessPort readiness,
            ImageUpdates imageUpdates, ExternalServiceActivationRepositoryPort activations, ServiceEvents events,
            InstalledModelNames installedModels) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.types = Objects.requireNonNull(types, "types");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.routerClients = Objects.requireNonNull(routerClients, "routerClients");
        this.readiness = Objects.requireNonNull(readiness, "readiness");
        this.imageUpdates = Objects.requireNonNull(imageUpdates, "imageUpdates");
        this.activations = Objects.requireNonNull(activations, "activations");
        this.events = Objects.requireNonNull(events, "events");
        this.pageVariables = new ServicePageVariables(Objects.requireNonNull(installedModels, "installedModels"));
    }

    @Override
    public LlmServiceEditor editor(LlmServiceId id) {
        LlmService service = service(id);
        ProvidedLlmServiceType type = typeOf(service);
        List<LlmDevice> found = devices.devices();
        Html settings = type.type().settingsPage().render(config(service, found),
                type.pageContext(renderer, ServiceTasks.NONE, pageVariables.of(service.id())));
        return editor(service, type, found, settings);
    }

    @Override
    public EditOutcome submit(LlmServiceId id, LlmServiceChanges changes) {
        Objects.requireNonNull(changes, "changes");
        LlmService service = service(id);
        ProvidedLlmServiceType type = typeOf(service);
        List<LlmDevice> found = devices.devices();
        new LlmServiceNames(repository).requireUnique(changes.name(), Optional.of(id));
        LlmService changed = exporting(service.configured(changes.name(), service.settings(),
                new LlmDeviceNeed(type.type()).assignment(assignment(changes, service, found))), type, changes, found)
                .reachableAs(urlNameOf(changes, service));
        requireNoActiveUrlNameClash(changed);
        SubmitResult result = type.type().settingsPage()
                .submit(config(changed, found), new FormData(changes.form()),
                        type.pageContext(renderer, ServiceTasks.NONE, pageVariables.of(changed.id())));
        return switch (result) {
            case SubmitResult.Saved saved -> save(changed, withPickedImage(type, saved.settings(), changes.pickedImage()));
            case SubmitResult.Invalid invalid -> new EditOutcome.Invalid(editor(changed, type, found, invalid.page()));
            case SubmitResult.Preview preview -> new EditOutcome.Invalid(editor(changed, type, found, preview.page()));
        };
    }

    private LlmService service(LlmServiceId id) {
        Objects.requireNonNull(id, "id");
        return repository.find(id).orElseThrow(() -> new LlmServiceNotFoundException(id));
    }

    private ProvidedLlmServiceType typeOf(LlmService service) {
        return types.find(service.type())
                .orElseThrow(() -> new LlmServiceNotEditableException(service.id(), service.type()));
    }

    private Optional<LlmServiceUrlName> urlNameOf(LlmServiceChanges changes, LlmService service) {
        return changes.urlName().map(String::strip)
                .map(text -> text.isEmpty() ? Optional.<LlmServiceUrlName>empty() : Optional.of(new LlmServiceUrlName(text)))
                .orElse(service.urlName());
    }

    private void requireNoActiveUrlNameClash(LlmService changed) {
        List<ManagedContainer> containers = runtime.containers();
        ServiceContainers running = new ServiceContainers(runtime);
        if (!running.isRunning(changed.id(), containers)) {
            return;
        }
        repository.findAll().stream().filter(changed::sharesUrlNameWith).filter(other -> running.isRunning(other.id(), containers)).findFirst()
                .ifPresent(other -> {
                    throw new IllegalArgumentException("The running service " + other.name() + " has the URL name "
                            + changed.urlSegment() + "; stop one of them first");
                });
    }

    private DeviceAssignment assignment(LlmServiceChanges changes, LlmService service, List<LlmDevice> found) {
        Set<LlmDeviceId> assignable = new HashSet<>(service.devices().devices());
        found.forEach(device -> assignable.add(device.id()));
        changes.devices().stream().filter(device -> !assignable.contains(device)).findFirst().ifPresent(device -> {
            throw new IllegalArgumentException("Unknown device " + device);
        });
        return new DeviceAssignment(changes.devices());
    }

    private LlmServiceConfig config(LlmService service, List<LlmDevice> found) {
        return new LlmServiceConfigs(secrets).forPage(service, found);
    }

    private Optional<String> imageFieldOf(ProvidedLlmServiceType type) {
        return Optional.of(type.type()).filter(ImageVersioning.class::isInstance).map(ImageVersioning.class::cast)
                .map(ImageVersioning::imageField);
    }

    private Settings withPickedImage(ProvidedLlmServiceType type, Settings saved, Optional<String> pickedImage) {
        if (pickedImage.isEmpty() || !(type.type() instanceof ImageVersioning versioning)) {
            return saved;
        }
        return versioning.withImage(saved, new ImageReference(pickedImage.get()).value());
    }

    private EditOutcome save(LlmService changed, Settings saved) {
        LlmService configured = changed.configured(changed.name(), saved.values(), changed.devices());
        repository.save(configured);
        secrets.replace(changed.id(), new ServiceSecrets().afterSave(saved.secrets(), secrets.secretsOf(changed.id())));
        events.changed(configured);
        return new EditOutcome.Saved();
    }

    private LlmServiceEditor editor(LlmService service, ProvidedLlmServiceType type, List<LlmDevice> found, Html settings) {
        LlmServiceStatuses statuses = new LlmServiceStatuses(types, new LlmServiceConfigs(secrets), routerClients,
                readiness, imageUpdates, activations.load());
        LlmService stored = repository.find(service.id()).orElse(service);
        return new LlmServiceEditor(service.id(), service.name(), type.type().displayName(),
                deviceChoices(service.devices(), found), settings.value(),
                statuses.statusOf(stored, new ServiceContainers(runtime).of(service.id()), found), imageUpdates.offersVersions(type),
                imageFieldOf(type), new LlmDeviceNeed(type.type()).needsLlmDevices(), webInterfaceChoices(service, type, found),
                service.urlName());
    }

    private LlmService exporting(LlmService service, ProvidedLlmServiceType type, LlmServiceChanges changes, List<LlmDevice> found) {
        return changes.webInterfaces().map(names -> service.exporting(new WebInterfaceSelection(
                new WebInterfaceDefinitions(type.type(), config(service, found)).all().stream().map(WebInterfaceDefinition::name).filter(names::contains)
                        .map(WebInterfaceName::new).collect(Collectors.toSet())))).orElse(service);
    }

    private List<WebInterfaceChoice> webInterfaceChoices(LlmService service, ProvidedLlmServiceType type, List<LlmDevice> found) {
        WebInterfaceDefinitions definitions = new WebInterfaceDefinitions(type.type(), config(service, found));
        return definitions.all().stream()
                .map(definition -> new WebInterfaceChoice(definition.name(), definition.title(), definitions.isExported(definition, service)))
                .toList();
    }

    private List<DeviceChoice> deviceChoices(DeviceAssignment assignment, List<LlmDevice> found) {
        Stream<DeviceChoice> foundDevices = found.stream().map(device -> new DeviceChoice(device.id(), device.label(), device.name(),
                device.kind(), assignment.devices().contains(device.id()), false));
        Stream<DeviceChoice> missingDevices = assignment.resolveAgainst(found).stream()
                .filter(AssignedDevice::isMissing)
                .map(missing -> new DeviceChoice(missing.id(), missing.id().value(), missing.id().value(),
                        missing.id().isCpu() ? LlmDeviceKind.CPU : LlmDeviceKind.DISCRETE_GPU, true, true));
        return Stream.concat(foundDevices, missingDevices).sorted(Comparator.comparing(DeviceChoice::id)).toList();
    }
}
