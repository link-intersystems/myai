package com.linkintersystems.myai.application.profile;

import com.linkintersystems.myai.application.device.ListLlmDevicesPortImplementor;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.application.router.ActivateRoutingStrategyPortImplementor;
import com.linkintersystems.myai.application.router.RoutingStrategyTypes;
import com.linkintersystems.myai.application.service.EditLlmServicePortImplementor;
import com.linkintersystems.myai.application.service.ExternalLlmServiceActivationPortImplementor;
import com.linkintersystems.myai.application.service.FakeExternalLlmServiceType;
import com.linkintersystems.myai.application.service.FakeLlmServiceType;
import com.linkintersystems.myai.application.service.ImageUpdates;
import com.linkintersystems.myai.application.service.LlmServiceLifecyclePortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceSuspensionPortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.application.service.RouterClients;
import com.linkintersystems.myai.application.service.ServiceEventsRecorder;
import com.linkintersystems.myai.application.service.ServicePanelPortImplementor;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import com.linkintersystems.myai.domain.plugin.PluginApiVersion;
import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.PluginVersion;
import com.linkintersystems.myai.domain.profile.LlmProfile;
import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.RoutingContext;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.plugin.api.RoutingPlugin;
import com.linkintersystems.myai.plugin.api.RoutingStrategy;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.TypeId;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.device.LlmDeviceDiscoveryPortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import com.linkintersystems.myai.port.out.http.ServiceReadinessPortMock;
import com.linkintersystems.myai.port.out.image.ImageUpdateCheckRepositoryPortMock;
import com.linkintersystems.myai.port.out.image.ImageUpdateSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import com.linkintersystems.myai.port.out.plugin.PluginResourcesMock;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPortMock;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePortMock;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceBindingSettingsPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceRunStatePortMock;
import com.linkintersystems.myai.port.out.service.SecretStorePortMock;
import com.linkintersystems.myai.port.out.service.ServiceTokenKeyPortMock;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPortMock;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

final class LlmProfileSwitchFixture {

    static final LlmServiceTypeId FAKE = new LlmServiceTypeId("fake");
    static final LlmServiceTypeId FAKE_EXTERNAL = new LlmServiceTypeId("fake-external");

    final LlmProfileRepositoryPortMock profiles = new LlmProfileRepositoryPortMock();
    final LlmServiceRepositoryPortMock services = new LlmServiceRepositoryPortMock();
    final ContainerRuntimePortMock runtime = new ContainerRuntimePortMock();
    final ExternalServiceActivationRepositoryPortMock activations = new ExternalServiceActivationRepositoryPortMock();
    final RouterSettingsRepositoryPortMock router = new RouterSettingsRepositoryPortMock();
    final LlmServiceRunStatePortMock runState = new LlmServiceRunStatePortMock();
    final LlmDeviceDiscoveryPortMock discovery = new LlmDeviceDiscoveryPortMock();
    final HeldExecutor background = new HeldExecutor();
    final PluginRegistry plugins = new PluginRegistry();
    final LlmServiceTypes types = new LlmServiceTypes(plugins);
    final LlmServiceLifecyclePortImplementor lifecycle = new LlmServiceLifecyclePortImplementor(services, types,
            new ListLlmDevicesPortImplementor(discovery), new SecretStorePortMock(), runtime,
            new RouterClients(new ServiceTokenKeyPortMock(), "http://myai:8080/router"), runState, new RegistryCredentialStorePortMock(),
            new ServiceEventsRecorder());
    final ExternalLlmServiceActivationPortImplementor externalActivation = new ExternalLlmServiceActivationPortImplementor(services, types,
            activations);
    final ActivateRoutingStrategyPortImplementor routing = new ActivateRoutingStrategyPortImplementor(new RoutingStrategyTypes(plugins), router);
    final LlmProfileSwitcher switcher = new LlmProfileSwitcher(profiles, services, types, runtime, activations, router,
            new SwitchOperations(lifecycle, externalActivation, routing), background);
    final LlmProfilesPortImplementor profilesPort = new LlmProfilesPortImplementor(profiles, services, types,
            new ListLlmDevicesPortImplementor(discovery), router, switcher, new RoutingStrategyTypes(plugins));
    final ActiveLlmProfileGuard guard = new ActiveLlmProfileGuard(switcher, profiles);
    final GuardedLlmServiceLifecyclePortImplementor manualLifecycle = new GuardedLlmServiceLifecyclePortImplementor(lifecycle, guard);
    final GuardedExternalLlmServiceActivationPortImplementor manualExternalActivation =
            new GuardedExternalLlmServiceActivationPortImplementor(externalActivation, guard);
    final GuardedActivateRoutingStrategyPortImplementor manualRouting = new GuardedActivateRoutingStrategyPortImplementor(routing, guard);
    final ServiceHttpPortMock http = new ServiceHttpPortMock();

    LlmProfileSwitchFixture() {
        installFakePlugin();
    }

    LlmServiceId managed(String id, String name) {
        return saved(new LlmService(new LlmServiceId(id), new LlmServiceName(name), FAKE, Map.of("context", "4096"),
                new DeviceAssignment(Set.of())));
    }

    LlmServiceId managedOn(String id, String name, LlmDeviceId device) {
        return saved(new LlmService(new LlmServiceId(id), new LlmServiceName(name), FAKE, Map.of("context", "4096"),
                new DeviceAssignment(Set.of(device))));
    }

    LlmDeviceId gpu(String slot) {
        LlmDeviceId id = new LlmDeviceId(slot);
        discovery.put(new LlmDevice(id, LlmDeviceKind.DISCRETE_GPU, "R9700", List.of("/dev/dri/renderD128")));
        return id;
    }

    LlmServiceId external(String id, String name) {
        return saved(new LlmService(new LlmServiceId(id), new LlmServiceName(name), FAKE_EXTERNAL, Map.of(), new DeviceAssignment(Set.of())));
    }

    LlmServiceId ofUnknownType(String id, String name) {
        return saved(new LlmService(new LlmServiceId(id), new LlmServiceName(name), new LlmServiceTypeId("gone"), Map.of(),
                new DeviceAssignment(Set.of())));
    }

    RoutingStrategyId strategy(String id, String name) {
        return strategyOfType(id, name, "fake-routing");
    }

    RoutingStrategyId strategyOfType(String id, String name, String type) {
        RoutingStrategyConfig strategy = new RoutingStrategyConfig(new RoutingStrategyId(id), new RoutingStrategyName(name),
                new RoutingStrategyTypeId(type), Map.of());
        router.save(router.load().with(strategy));
        return strategy.id();
    }

    LlmProfileId profile(String id, String name, Optional<RoutingStrategyId> strategy, LlmServiceId... members) {
        LlmProfile profile = new LlmProfile(new LlmProfileId(id), new LlmProfileName(name),
                Arrays.stream(members).collect(Collectors.toSet()), strategy);
        profiles.save(profiles.load().with(profile));
        return profile.id();
    }

    LlmServiceSuspensionPortImplementor suspension() {
        return new LlmServiceSuspensionPortImplementor(new LlmServiceBindingSettingsPortMock(), runState, services, lifecycle, runtime);
    }

    ServicePanelPortImplementor panel() {
        return new ServicePanelPortImplementor(services, types, new ListLlmDevicesPortImplementor(discovery), new SecretStorePortMock(),
                runtime, http, new TemplateRenderingPortMock(), new RegistryCredentialStorePortMock(), new ServiceEventsRecorder());
    }

    EditLlmServicePortImplementor edit() {
        return new EditLlmServicePortImplementor(services, new SecretStorePortMock(), types, new ListLlmDevicesPortImplementor(discovery),
                new TemplateRenderingPortMock(), runtime, new RouterClients(new ServiceTokenKeyPortMock(), "http://myai:8080/router"),
                new ServiceReadinessPortMock(), new ImageUpdates(new ImageUpdateCheckRepositoryPortMock(),
                        new ImageUpdateSettingsRepositoryPortMock(), runtime), activations, new ServiceEventsRecorder());
    }

    void start(LlmServiceId service) {
        lifecycle.start(service, ConflictResolution.START_ANYWAY);
    }

    boolean isRunning(LlmServiceId service) {
        return runtime.containerOf(service).filter(container -> container.isRunning()).isPresent();
    }

    boolean isActive(LlmServiceId external) {
        return activations.load().isActive(external);
    }

    Optional<RoutingStrategyId> activeStrategy() {
        return router.load().activeStrategy();
    }

    Optional<LlmProfileId> activeProfile() {
        return profiles.load().activeProfile();
    }

    private LlmServiceId saved(LlmService service) {
        services.save(service);
        return service.id();
    }

    private void installFakePlugin() {
        List<LlmServiceType> serviceTypes = List.of(new FakeLlmServiceType(), new FakeExternalLlmServiceType());
        List<RoutingStrategyType> routingTypes = List.of(new MinimalRoutingStrategyType());
        plugins.register(List.of(
                new LoadedPlugin(fakeDescriptor("fake"), (LlmServicePlugin) () -> serviceTypes, new PluginResourcesMock()),
                new LoadedPlugin(fakeDescriptor("fake-routing"), (RoutingPlugin) () -> routingTypes, new PluginResourcesMock())));
    }

    private PluginDescriptor fakeDescriptor(String id) {
        return new PluginDescriptor(new PluginId(id), new PluginVersion("1.0"), new PluginApiVersion("1.0"));
    }

    private static final class MinimalRoutingStrategyType implements RoutingStrategyType {

        @Override
        public TypeId id() {
            return new TypeId("fake-routing");
        }

        @Override
        public String displayName() {
            return "Fake routing";
        }

        @Override
        public Settings defaultSettings() {
            return new Settings(Map.of(), Map.of());
        }

        @Override
        public SettingsPage<Settings> settingsPage() {
            throw new UnsupportedOperationException("The fake routing strategy has no settings page");
        }

        @Override
        public RoutingStrategy create(Settings settings, RoutingContext context) {
            return request -> new RoutingDecision.Reject(400, "fake");
        }
    }
}
