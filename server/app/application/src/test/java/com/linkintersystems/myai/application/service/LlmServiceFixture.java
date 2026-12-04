package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.application.device.ListLlmDevicesPortImplementor;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import com.linkintersystems.myai.domain.plugin.PluginApiVersion;
import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.PluginVersion;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.port.in.service.LlmServiceChanges;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.device.LlmDeviceDiscoveryPortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import com.linkintersystems.myai.port.out.http.ServiceReadinessPortMock;
import com.linkintersystems.myai.port.out.image.ImageUpdateCheckRepositoryPortMock;
import com.linkintersystems.myai.port.out.image.ImageUpdateSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import com.linkintersystems.myai.port.out.plugin.PluginResourcesMock;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPortMock;
import com.linkintersystems.myai.port.out.registry.ImageRegistryPortMock;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePortMock;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceBindingSettingsPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceRunStatePortMock;
import com.linkintersystems.myai.port.out.service.SecretStorePortMock;
import com.linkintersystems.myai.port.out.service.ServiceTokenKeyPortMock;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPortMock;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class LlmServiceFixture {

    static final LlmServiceTypeId FAKE = new LlmServiceTypeId("fake");
    static final LlmServiceTypeId FAKE_EXTERNAL = new LlmServiceTypeId("fake-external");

    final LlmServiceRepositoryPortMock repository = new LlmServiceRepositoryPortMock();
    final SecretStorePortMock secrets = new SecretStorePortMock();
    final ContainerRuntimePortMock runtime = new ContainerRuntimePortMock();
    final LlmServiceRunStatePortMock runState = new LlmServiceRunStatePortMock();
    final ImageUpdateCheckRepositoryPortMock imageUpdateChecks = new ImageUpdateCheckRepositoryPortMock();
    final ImageUpdateSettingsRepositoryPortMock imageUpdateSettings = new ImageUpdateSettingsRepositoryPortMock();
    final ImageRegistryPortMock registry = new ImageRegistryPortMock();
    final RegistryCredentialStorePortMock registryCredentials = new RegistryCredentialStorePortMock();
    final ImageUpdates imageUpdates = new ImageUpdates(imageUpdateChecks, imageUpdateSettings, runtime);
    final ExternalServiceActivationRepositoryPortMock activations = new ExternalServiceActivationRepositoryPortMock();
    final LlmProfileRepositoryPortMock profiles = new LlmProfileRepositoryPortMock();
    final LlmServiceBindingSettingsPortMock bindingSettings = new LlmServiceBindingSettingsPortMock();
    final RouterClients routerClients = new RouterClients(new ServiceTokenKeyPortMock(), "http://myai:8080/router");
    final ServiceHttpPortMock http = new ServiceHttpPortMock();
    final ServiceReadinessPortMock readiness = new ServiceReadinessPortMock();
    final PluginRegistry plugins = new PluginRegistry();
    final LlmServiceTypes types = new LlmServiceTypes(plugins);
    final FakeLlmServiceType fake = new FakeLlmServiceType();
    final LlmDeviceDiscoveryPortMock discovery = new LlmDeviceDiscoveryPortMock();
    final ListLlmDevicesPortImplementor devices = new ListLlmDevicesPortImplementor(discovery);
    final ServiceEvents events = new PluginServiceEvents(types, devices, secrets, runtime, http, readiness,
            new ReadinessPolling(Duration.ZERO, 3), Runnable::run);
    final LlmDevice gpu0 = device("0000:03:00.0", LlmDeviceKind.DISCRETE_GPU);
    final LlmDevice gpu1 = device("0000:07:00.0", LlmDeviceKind.DISCRETE_GPU);
    final LlmDevice cpu = new LlmDevice(LlmDeviceId.CPU, LlmDeviceKind.CPU, "CPU", List.of());

    LlmServiceFixture() {
        discovery.put(gpu0);
        discovery.put(gpu1);
        discovery.put(cpu);
        installFakePlugin();
    }

    void installFakePlugin() {
        List<LlmServiceType> fakes = List.of(fake, new FakeExternalLlmServiceType());
        PluginDescriptor descriptor = new PluginDescriptor(new PluginId("fake"), new PluginVersion("1.0"),
                new PluginApiVersion("1.0"));
        plugins.register(List.of(new LoadedPlugin(descriptor, (LlmServicePlugin) () -> fakes, new PluginResourcesMock())));
    }

    void removeFakePlugin() {
        plugins.register(List.of());
    }

    CreateLlmServicePortImplementor create() {
        return new CreateLlmServicePortImplementor(repository, secrets, types, events);
    }

    EditLlmServicePortImplementor edit() {
        return new EditLlmServicePortImplementor(repository, secrets, types, devices, new TemplateRenderingPortMock(),
                runtime, routerClients, readiness, imageUpdates, activations, events);
    }

    ListLlmServicesPortImplementor list() {
        return new ListLlmServicesPortImplementor(repository, types, devices, secrets, runtime, routerClients,
                readiness, imageUpdates, activations);
    }

    RemoveLlmServicePortImplementor remove() {
        return new RemoveLlmServicePortImplementor(repository, secrets, runtime, runState, imageUpdateChecks, activations, profiles,
                events);
    }

    ExternalLlmServiceActivationPortImplementor activation() {
        return new ExternalLlmServiceActivationPortImplementor(repository, types, activations);
    }

    ServiceEndpoints endpoints() {
        return new ServiceEndpoints(repository, types, devices, secrets, runtime, activations);
    }

    ImageUpdateCheckPortImplementor imageUpdateCheck(Clock clock) {
        return new ImageUpdateCheckPortImplementor(repository, types, secrets, devices, registry, registryCredentials, imageUpdateChecks,
                imageUpdateSettings, clock);
    }

    BrowseImageVersionsPortImplementor browseImageVersions(Clock clock) {
        return new BrowseImageVersionsPortImplementor(repository, types, secrets, devices, registry, registryCredentials, imageUpdateChecks,
                imageUpdateSettings, clock);
    }

    ServicePanelPortImplementor panel() {
        return new ServicePanelPortImplementor(repository, types, devices, secrets, runtime, http,
                new TemplateRenderingPortMock(), registryCredentials, events);
    }

    LlmServiceLifecyclePortImplementor lifecycle() {
        return new LlmServiceLifecyclePortImplementor(repository, types, devices, secrets, runtime, routerClients,
                runState, registryCredentials, events);
    }

    LlmServiceSuspensionPortImplementor suspension() {
        return new LlmServiceSuspensionPortImplementor(bindingSettings, runState, repository, lifecycle(), runtime);
    }

    void assign(LlmServiceId id, LlmDeviceId... assigned) {
        edit().submit(id, new LlmServiceChanges(repository.find(id).orElseThrow().name(), Set.of(assigned),
                Map.of("context", List.of(repository.find(id).orElseThrow().settings().get("context")))));
    }

    void reachableAs(LlmServiceId id, String urlName) {
        LlmService stored = repository.find(id).orElseThrow();
        edit().submit(id, new LlmServiceChanges(stored.name(), stored.devices().devices(),
                Map.of("context", List.of(stored.settings().get("context"))), Optional.empty(), Optional.empty(), Optional.of(urlName)));
    }

    LlmServiceId createService(String name) {
        return create().create(FAKE, new LlmServiceName(name));
    }

    LlmServiceId createExternalService(String name) {
        return create().create(FAKE_EXTERNAL, new LlmServiceName(name));
    }

    private LlmDevice device(String slot, LlmDeviceKind kind) {
        return new LlmDevice(new LlmDeviceId(slot), kind, "R9700", List.of("/dev/dri/renderD" + slot.substring(6, 7)));
    }
}
