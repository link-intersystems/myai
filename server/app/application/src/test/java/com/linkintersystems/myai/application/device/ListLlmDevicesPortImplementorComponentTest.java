package com.linkintersystems.myai.application.device;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import com.linkintersystems.myai.port.out.device.LlmDeviceDiscoveryPortMock;
import java.util.List;
import org.junit.jupiter.api.Test;

class ListLlmDevicesPortImplementorComponentTest {

    private final LlmDeviceDiscoveryPortMock discovery = new LlmDeviceDiscoveryPortMock();
    private final ListLlmDevicesPortImplementor devices = new ListLlmDevicesPortImplementor(discovery);

    @Test
    void listsTheDiscoveredDevicesGpusBySlotThenTheCpu() {
        discovery.put(new LlmDevice(LlmDeviceId.CPU, LlmDeviceKind.CPU, "Ryzen 9 9900X", List.of()));
        discovery.put(gpu("0000:7a:00.0", LlmDeviceKind.INTEGRATED_GPU));
        discovery.put(gpu("0000:03:00.0", LlmDeviceKind.DISCRETE_GPU));

        assertThat(devices.devices()).extracting(device -> device.id().value())
                .containsExactly("0000:03:00.0", "0000:7a:00.0", "cpu");
    }

    private LlmDevice gpu(String slot, LlmDeviceKind kind) {
        return new LlmDevice(new LlmDeviceId(slot), kind, "GPU", List.of());
    }
}
