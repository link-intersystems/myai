package com.linkintersystems.myai.application.modelmanager;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.application.device.ListLlmDevicesPortImplementor;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.application.router.RoutingStrategyTypes;
import com.linkintersystems.myai.application.service.LlmServiceLifecyclePortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.application.service.ModelManagedServices;
import com.linkintersystems.myai.application.service.PluginServiceEvents;
import com.linkintersystems.myai.application.service.ReadinessPolling;
import com.linkintersystems.myai.application.service.RemoveLlmServicePortImplementor;
import com.linkintersystems.myai.application.service.RouterClients;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.plugin.PluginApiVersion;
import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.PluginVersion;
import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.domain.user.UserName;
import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.RoutingPlugin;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.port.in.modelmanager.ModelManagerView;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.device.LlmDeviceDiscoveryPortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import com.linkintersystems.myai.port.out.http.ServiceReadinessPortMock;
import com.linkintersystems.myai.port.out.image.ImageUpdateCheckRepositoryPortMock;
import com.linkintersystems.myai.port.out.modelmanager.ModelManagerSwitchRepositoryPortMock;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import com.linkintersystems.myai.port.out.plugin.PluginResourcesMock;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPortMock;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePortMock;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.LlmServiceRunStatePortMock;
import com.linkintersystems.myai.port.out.service.SecretStorePortMock;
import com.linkintersystems.myai.port.out.service.ServiceTokenKeyPortMock;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Predicate;

final class ModelManagerFixture implements AutoCloseable {

    static final UserName ALICE = new UserName("alice");
    private static final Duration PATIENCE = Duration.ofSeconds(10);

    final LlmServiceId service = new LlmServiceId("ollama-1");
    final LlmServiceRepositoryPortMock repository = new LlmServiceRepositoryPortMock();
    final SecretStorePortMock secrets = new SecretStorePortMock();
    final ContainerRuntimePortMock runtime = new ContainerRuntimePortMock();
    final RegistryCredentialStorePortMock registryCredentials = new RegistryCredentialStorePortMock();
    final ServiceHttpPortMock http = new ServiceHttpPortMock();
    final ModelManagerSwitchRepositoryPortMock switches = new ModelManagerSwitchRepositoryPortMock();
    final RouterSettingsRepositoryPortMock routerSettings = new RouterSettingsRepositoryPortMock();
    final PluginRegistry plugins = new PluginRegistry();
    final LlmServiceTypes types = new LlmServiceTypes(plugins);
    final ListLlmDevicesPortImplementor devices = new ListLlmDevicesPortImplementor(new LlmDeviceDiscoveryPortMock());
    final FakeModelStorage storage = new FakeModelStorage();
    final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    final ModelManagedServices services = new ModelManagedServices(repository, types, devices, secrets, runtime, http,
            registryCredentials);
    final ModelQueues queues = new ModelQueues(services, executor, Clock.systemUTC());
    final ModelManagerStateChanges stateChanges = new ModelManagerStateChanges(queues, switches);
    final ModelManagerPortImplementor manager = new ModelManagerPortImplementor(services, switches, queues,
            routerSettings, new RoutingStrategyTypes(plugins));
    final ModelManagerSwitchPortImplementor switchPort = new ModelManagerSwitchPortImplementor(services, switches, queues);

    ModelManagerFixture() {
        List<LlmServiceType> serviceTypes = List.of(new FakeModelManagedType());
        List<RoutingStrategyType> routingTypes = List.of(new FakeRoutingType());
        plugins.register(List.of(
                new LoadedPlugin(descriptor("fake-models"), (LlmServicePlugin) () -> serviceTypes, new PluginResourcesMock()),
                new LoadedPlugin(descriptor("fake-routing"), (RoutingPlugin) () -> routingTypes, new PluginResourcesMock())));
        runtime.answerCommands(storage);
        repository.save(new LlmService(service, new LlmServiceName("Ollama"), new LlmServiceTypeId("fake-models"),
                Map.of("model", "selected"), new DeviceAssignment(Set.of())));
    }

    LlmServiceLifecyclePortImplementor lifecycle() {
        return new LlmServiceLifecyclePortImplementor(repository, types, devices, secrets, runtime,
                new RouterClients(new ServiceTokenKeyPortMock(), "http://myai:8080/router"), new LlmServiceRunStatePortMock(),
                registryCredentials, events(), stateChanges);
    }

    RemoveLlmServicePortImplementor removal() {
        return new RemoveLlmServicePortImplementor(repository, secrets, runtime, new LlmServiceRunStatePortMock(),
                new ImageUpdateCheckRepositoryPortMock(), new ExternalServiceActivationRepositoryPortMock(),
                new LlmProfileRepositoryPortMock(), events(), stateChanges);
    }

    void start() {
        lifecycle().start(service, ConflictResolution.START_ANYWAY);
    }

    void routeTo(String model) {
        routerSettings.save(RouterSettings.NONE.with(new RoutingStrategyConfig(new RoutingStrategyId("coding"),
                new RoutingStrategyName("Coding"), new RoutingStrategyTypeId("fake-routing"),
                Map.of("service", service.value(), "model", model))));
    }

    ModelManagerView awaitView(Predicate<ModelManagerView> condition) {
        long deadline = System.nanoTime() + PATIENCE.toNanos();
        ModelManagerView view = manager.status(service);
        while (!condition.test(view)) {
            assertThat(System.nanoTime()).as("waited for the model manager, last saw %s", view).isLessThan(deadline);
            sleep();
            view = manager.status(service);
        }
        return view;
    }

    ModelManagerView awaitIdle() {
        return awaitView(view -> !view.busy());
    }

    void awaitCommand(String command) {
        long deadline = System.nanoTime() + PATIENCE.toNanos();
        while (!storage.commands().contains(command)) {
            assertThat(System.nanoTime()).as("waited for %s, saw %s", command, storage.commands()).isLessThan(deadline);
            sleep();
        }
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }

    private PluginServiceEvents events() {
        return new PluginServiceEvents(types, devices, secrets, runtime, http, new ServiceReadinessPortMock(),
                new ReadinessPolling(Duration.ZERO, 1), Runnable::run);
    }

    private PluginDescriptor descriptor(String id) {
        return new PluginDescriptor(new PluginId(id), new PluginVersion("1.0"), new PluginApiVersion("1.0"));
    }

    private void sleep() {
        try {
            Thread.sleep(10);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
