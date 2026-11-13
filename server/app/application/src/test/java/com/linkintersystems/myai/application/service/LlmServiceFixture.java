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
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import com.linkintersystems.myai.port.out.device.LlmDeviceDiscoveryPortMock;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import com.linkintersystems.myai.port.out.plugin.PluginResourcesMock;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPortMock;
import com.linkintersystems.myai.port.out.service.SecretStorePortMock;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPortMock;
import java.util.List;

final class LlmServiceFixture {

    static final LlmServiceTypeId FAKE = new LlmServiceTypeId("fake");

    final LlmServiceRepositoryPortMock repository = new LlmServiceRepositoryPortMock();
    final SecretStorePortMock secrets = new SecretStorePortMock();
    final PluginRegistry plugins = new PluginRegistry();
    final LlmServiceTypes types = new LlmServiceTypes(plugins);
    final LlmDeviceDiscoveryPortMock discovery = new LlmDeviceDiscoveryPortMock();
    final ListLlmDevicesPortImplementor devices = new ListLlmDevicesPortImplementor(discovery);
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
        LlmServiceType fake = new FakeLlmServiceType();
        PluginDescriptor descriptor = new PluginDescriptor(new PluginId("fake"), new PluginVersion("1.0"),
                new PluginApiVersion("1.0"));
        plugins.register(List.of(new LoadedPlugin(descriptor, new MyaiPlugin() {
            @Override
            public List<LlmServiceType> llmServiceTypes() {
                return List.of(fake);
            }
        }, new PluginResourcesMock())));
    }

    void removeFakePlugin() {
        plugins.register(List.of());
    }

    CreateLlmServicePortImplementor create() {
        return new CreateLlmServicePortImplementor(repository, secrets, types);
    }

    EditLlmServicePortImplementor edit() {
        return new EditLlmServicePortImplementor(repository, secrets, types, devices, new TemplateRenderingPortMock());
    }

    ListLlmServicesPortImplementor list() {
        return new ListLlmServicesPortImplementor(repository, types, devices);
    }

    RemoveLlmServicePortImplementor remove() {
        return new RemoveLlmServicePortImplementor(repository, secrets);
    }

    LlmServiceId createService(String name) {
        return create().create(FAKE, new LlmServiceName(name));
    }

    private LlmDevice device(String slot, LlmDeviceKind kind) {
        return new LlmDevice(new LlmDeviceId(slot), kind, "R9700", List.of());
    }
}
