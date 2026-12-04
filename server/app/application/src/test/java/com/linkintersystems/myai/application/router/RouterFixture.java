package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.application.device.ListLlmDevicesPortImplementor;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.application.service.CreateLlmServicePortImplementor;
import com.linkintersystems.myai.application.service.EditLlmServicePortImplementor;
import com.linkintersystems.myai.application.service.EndpointServiceDirectory;
import com.linkintersystems.myai.application.service.ExternalLlmServiceActivationPortImplementor;
import com.linkintersystems.myai.application.service.FakeExternalLlmServiceType;
import com.linkintersystems.myai.application.service.FakeLlmServiceType;
import com.linkintersystems.myai.application.service.ImageUpdates;
import com.linkintersystems.myai.application.service.LlmServiceLifecyclePortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.application.service.RouterClients;
import com.linkintersystems.myai.application.service.ServiceEndpoints;
import com.linkintersystems.myai.application.service.ServiceEventsRecorder;
import com.linkintersystems.myai.domain.plugin.PluginApiVersion;
import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.PluginVersion;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.RoutingPlugin;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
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
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePortMock;
import com.linkintersystems.myai.port.out.router.ApiTranslationPortMock;
import com.linkintersystems.myai.port.out.router.ForwardingPortMock;
import com.linkintersystems.myai.port.out.router.InferenceJsonPortMock;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceRunStatePortMock;
import com.linkintersystems.myai.port.out.service.SecretStorePortMock;
import com.linkintersystems.myai.port.out.service.ServiceTokenKeyPortMock;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPortMock;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class RouterFixture {

    final LlmServiceRepositoryPortMock repository = new LlmServiceRepositoryPortMock();
    final SecretStorePortMock secrets = new SecretStorePortMock();
    final ContainerRuntimePortMock runtime = new ContainerRuntimePortMock();
    final RouterClients routerClients = new RouterClients(new ServiceTokenKeyPortMock(), "http://myai:8080/router");
    final PluginRegistry plugins = new PluginRegistry();
    final LlmServiceTypes serviceTypes = new LlmServiceTypes(plugins);
    final RoutingStrategyTypes strategyTypes = new RoutingStrategyTypes(plugins);
    final ListLlmDevicesPortImplementor devices = new ListLlmDevicesPortImplementor(new LlmDeviceDiscoveryPortMock());
    final RouterSettingsRepositoryPortMock settings = new RouterSettingsRepositoryPortMock();
    final ForwardingPortMock forwarding = new ForwardingPortMock();
    final FakeRoutingStrategyType strategy = new FakeRoutingStrategyType();
    final ServiceHttpPortMock http = new ServiceHttpPortMock();
    final ExternalServiceActivationRepositoryPortMock activations = new ExternalServiceActivationRepositoryPortMock();
    final LlmProfileRepositoryPortMock profiles = new LlmProfileRepositoryPortMock();

    RouterFixture() {
        installPlugins(List.of(strategy));
    }

    void installPlugins(List<RoutingStrategyType> strategies) {
        List<LlmServiceType> types = List.of(new FakeLlmServiceType(), new FakeExternalLlmServiceType());
        plugins.register(List.of(
                new LoadedPlugin(fakeDescriptor("fake"), (LlmServicePlugin) () -> types, new PluginResourcesMock()),
                new LoadedPlugin(fakeDescriptor("fake-routing"), (RoutingPlugin) () -> strategies, new PluginResourcesMock())));
    }

    private PluginDescriptor fakeDescriptor(String id) {
        return new PluginDescriptor(new PluginId(id), new PluginVersion("1.0"), new PluginApiVersion("1.0"));
    }

    RouteRequestPortImplementor router() {
        return new RouteRequestPortImplementor(settings, strategyTypes, endpoints(), directory(), new InferenceJsonPortMock(),
                new ApiTranslationPortMock(), forwarding);
    }

    EditRoutingStrategyPortImplementor editing() {
        return new EditRoutingStrategyPortImplementor(strategyTypes, settings, new TemplateRenderingPortMock(), directory());
    }

    ServiceEndpoints endpoints() {
        return new ServiceEndpoints(repository, serviceTypes, devices, secrets, runtime, activations);
    }

    EndpointServiceDirectory directory() {
        return new EndpointServiceDirectory(endpoints(), serviceTypes, devices, secrets, http);
    }

    ActivateRoutingStrategyPortImplementor activation() {
        return new ActivateRoutingStrategyPortImplementor(strategyTypes, settings);
    }

    ListRoutingStrategiesPortImplementor list() {
        return new ListRoutingStrategiesPortImplementor(strategyTypes, settings);
    }

    CreateRoutingStrategyPortImplementor creation() {
        return new CreateRoutingStrategyPortImplementor(strategyTypes, settings);
    }

    RemoveRoutingStrategyPortImplementor removal() {
        return new RemoveRoutingStrategyPortImplementor(settings, profiles);
    }

    RoutingStrategyId fakeStrategy(String name) {
        return creation().create(new RoutingStrategyTypeId("fake-routing"), new RoutingStrategyName(name));
    }

    LlmServiceId managedService(String name, String token) {
        return managedService(name, token, "");
    }

    LlmServiceId managedService(String name, String token, String urlName) {
        LlmServiceId id = new CreateLlmServicePortImplementor(repository, secrets, serviceTypes, new ServiceEventsRecorder())
                .create(new LlmServiceTypeId("fake"), new LlmServiceName(name));
        new EditLlmServicePortImplementor(repository, secrets, serviceTypes, devices, new TemplateRenderingPortMock(),
                runtime, routerClients, new ServiceReadinessPortMock(),
                new ImageUpdates(new ImageUpdateCheckRepositoryPortMock(), new ImageUpdateSettingsRepositoryPortMock(), runtime),
                activations, new ServiceEventsRecorder())
                .submit(id, new LlmServiceChanges(new LlmServiceName(name), Set.of(),
                        Map.of("context", List.of("4096"), "token", List.of(token)), Optional.empty(), Optional.empty(),
                        Optional.of(urlName)));
        return id;
    }

    LlmServiceId externalService(String name) {
        return new CreateLlmServicePortImplementor(repository, secrets, serviceTypes, new ServiceEventsRecorder())
                .create(new LlmServiceTypeId("fake-external"), new LlmServiceName(name));
    }

    void deactivate(LlmServiceId id) {
        new ExternalLlmServiceActivationPortImplementor(repository, serviceTypes, activations).deactivate(id);
    }

    void start(LlmServiceId id) {
        new LlmServiceLifecyclePortImplementor(repository, serviceTypes, devices, secrets, runtime, routerClients,
                new LlmServiceRunStatePortMock(), new RegistryCredentialStorePortMock(), new ServiceEventsRecorder())
                .start(id, ConflictResolution.START_ANYWAY);
    }
}
