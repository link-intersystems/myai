package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.application.plugin.ServiceTasks;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ActionResult;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.ServicePanel;
import com.linkintersystems.myai.plugin.api.ServiceUnavailableException;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.in.service.PanelActionOutcome;
import com.linkintersystems.myai.port.in.service.ServicePanelPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.http.ServiceHttpPort;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

public final class ServicePanelPortImplementor implements ServicePanelPort {

    private final LlmServiceRepositoryPort repository;
    private final LlmServiceTypes types;
    private final ListLlmDevicesPort devices;
    private final SecretStorePort secrets;
    private final ContainerRuntimePort runtime;
    private final ServiceHttpPort http;
    private final TemplateRenderingPort renderer;
    private final PullCredentials pullCredentials;
    private final ServiceEvents events;
    private final ServicePageVariables pageVariables;

    public ServicePanelPortImplementor(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime, ServiceHttpPort http,
            TemplateRenderingPort renderer, RegistryCredentialStorePort registryCredentials, ServiceEvents events) {
        this(repository, types, devices, secrets, runtime, http, renderer, registryCredentials, events,
                InstalledModelNames.NONE);
    }

    public ServicePanelPortImplementor(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime, ServiceHttpPort http,
            TemplateRenderingPort renderer, RegistryCredentialStorePort registryCredentials, ServiceEvents events,
            InstalledModelNames installedModels) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.types = Objects.requireNonNull(types, "types");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.http = Objects.requireNonNull(http, "http");
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.pullCredentials = new PullCredentials(Objects.requireNonNull(registryCredentials, "registryCredentials"));
        this.events = Objects.requireNonNull(events, "events");
        this.pageVariables = new ServicePageVariables(Objects.requireNonNull(installedModels, "installedModels"));
    }

    @Override
    public Optional<String> panel(LlmServiceId id) {
        LlmService service = service(id);
        Optional<RunningPanel> running = running(service);
        if (running.isEmpty()) {
            return stopped(service);
        }
        return running.flatMap(panel -> answered(id,
                () -> Optional.of(panel.panel().renderPanel(panel.config(), panel.connection(), panel.pageContext(renderer)))));
    }

    @Override
    public Optional<String> summary(LlmServiceId id) {
        return running(service(id)).flatMap(panel -> answered(id,
                () -> panel.panel().renderSummary(panel.config(), panel.connection(), panel.pageContext(renderer))));
    }

    private Optional<String> answered(LlmServiceId id, Supplier<Optional<Html>> rendering) {
        try {
            return rendering.get().map(Html::value);
        } catch (ServiceUnavailableException e) {
            return Optional.of("<p class=\"warning\">The service does not answer yet. See its <a href=\"" + escaped(id.value())
                    + "#logs\">log</a> for what it is doing.<br><span class=\"muted\">" + escaped(e.getMessage())
                    + "</span></p>");
        }
    }

    @Override
    public PanelActionOutcome act(LlmServiceId id, String action, Map<String, List<String>> form) {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(form, "form");
        LlmService service = service(id);
        RunningPanel panel = running(service)
                .orElseThrow(() -> new IllegalStateException("The service is not running"));
        try {
            ActionResult result = panel.panel().act(panel.config(), action, new FormData(form), panel.connection(),
                    panel.pageContext(renderer));
            saveChangedSettings(service, result.changedSettings());
            return new PanelActionOutcome(result.success(), result.message());
        } catch (ServiceUnavailableException e) {
            return new PanelActionOutcome(false, e.getMessage());
        }
    }

    private void saveChangedSettings(LlmService service, Map<String, String> changedSettings) {
        if (changedSettings.isEmpty()) {
            return;
        }
        Map<String, String> settings = new LinkedHashMap<>(service.settings());
        settings.putAll(changedSettings);
        LlmService configured = service.configured(service.name(), settings, service.devices());
        repository.save(configured);
        events.changed(configured);
    }

    private LlmService service(LlmServiceId id) {
        Objects.requireNonNull(id, "id");
        return repository.find(id).orElseThrow(() -> new LlmServiceNotFoundException(id));
    }

    private Optional<String> stopped(LlmService service) {
        return types.find(service.type())
                .filter(type -> type.type() instanceof ServicePanel)
                .flatMap(type -> ((ServicePanel) type.type()).renderStoppedPanel(
                        new LlmServiceConfigs(secrets).forPage(service, devices.devices()),
                        type.pageContext(renderer, ServiceTasks.NONE, pageVariables.of(service.id()))))
                .map(Html::value);
    }

    private Optional<RunningPanel> running(LlmService service) {
        return types.find(service.type())
                .filter(type -> type.type() instanceof ServicePanel)
                .flatMap(type -> runningPanel(service, type));
    }

    private Optional<RunningPanel> runningPanel(LlmService service, ProvidedLlmServiceType type) {
        LlmServiceConfig config = new LlmServiceConfigs(secrets).forContainer(service, devices.devices());
        Map<String, String> headers = new ServiceCredentials().headersFor(type.type(), config);
        ServiceTasks tasks = new ContainerServiceTasks(service.id(), runtime, pullCredentials);
        Map<String, Object> variables = pageVariables.of(service.id());
        return new ServiceAddresses(runtime).addressOf(service, type, config).map(address -> new RunningPanel(
                (ServicePanel) type.type(), config, new HttpServiceConnection(address, headers, http), type, tasks, variables));
    }

    private String escaped(String text) {
        return String.valueOf(text).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private record RunningPanel(ServicePanel panel, LlmServiceConfig config, ServiceConnection connection,
            ProvidedLlmServiceType type, ServiceTasks tasks, Map<String, Object> variables) {

        PageContext pageContext(TemplateRenderingPort renderer) {
            return type.pageContext(renderer, tasks, variables);
        }
    }
}
