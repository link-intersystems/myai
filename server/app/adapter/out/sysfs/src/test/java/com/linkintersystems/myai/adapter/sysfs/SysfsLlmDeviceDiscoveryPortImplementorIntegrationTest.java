package com.linkintersystems.myai.adapter.sysfs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SysfsLlmDeviceDiscoveryPortImplementorIntegrationTest {

    @TempDir
    private Path root;

    private SysfsLlmDeviceDiscoveryPortImplementor discovery;

    @BeforeEach
    void createDiscovery() {
        discovery = new SysfsLlmDeviceDiscoveryPortImplementor(root.resolve("sys"), root.resolve("proc"),
                new IntegratedGpus(Set.of("0x1002:0x13c0")));
    }

    @Test
    void findsDiscreteAndIntegratedGpusBySlotWithTheirDeviceNodesAndTheCpu() throws IOException {
        pciDevice("0000:03:00.0", "0x030000", "0x1002", "0x7551", "card1", "renderD128");
        pciDevice("0000:07:00.0", "0x030000", "0x1002", "0x7551", "card2", "renderD129");
        pciDevice("0000:7a:00.0", "0x038000", "0x1002", "0x13c0", "card0", "renderD130");
        Files.writeString(dir("proc").resolve("cpuinfo"),
                "processor\t: 0\nmodel name\t: AMD Ryzen 9 9900X 12-Core Processor\n\nprocessor\t: 1\n");

        List<LlmDevice> devices = discovery.discover();

        assertThat(devices).extracting(device -> device.id().value(), LlmDevice::kind, LlmDevice::deviceNodes)
                .containsExactly(
                        tuple("0000:03:00.0", LlmDeviceKind.DISCRETE_GPU, List.of("/dev/dri/card1", "/dev/dri/renderD128")),
                        tuple("0000:07:00.0", LlmDeviceKind.DISCRETE_GPU, List.of("/dev/dri/card2", "/dev/dri/renderD129")),
                        tuple("0000:7a:00.0", LlmDeviceKind.INTEGRATED_GPU, List.of("/dev/dri/card0", "/dev/dri/renderD130")),
                        tuple("cpu", LlmDeviceKind.CPU, List.of()));
        assertThat(devices.getLast().name()).isEqualTo("AMD Ryzen 9 9900X 12-Core Processor");
    }

    @Test
    void namesGpusByProductNameOrPciId() throws IOException {
        Path named = pciDevice("0000:03:00.0", "0x030000", "0x1002", "0x7551", "card1", "renderD128");
        Files.writeString(named.resolve("product_name"), "AMD Radeon AI PRO R9700\n");
        pciDevice("0000:07:00.0", "0x030000", "0x1002", "0x7551", "card2", "renderD129");

        assertThat(discovery.discover()).extracting(LlmDevice::name)
                .containsExactly("AMD Radeon AI PRO R9700", "GPU 0x1002:0x7551", "CPU");
    }

    @Test
    void skipsNonDisplayDevicesAndGpusWithoutARenderNode() throws IOException {
        pciDevice("0000:01:00.0", "0x010802", "0x1d97", "0x1602");
        pciDevice("0000:03:00.0", "0x030000", "0x1002", "0x7551", "card1");

        assertThat(discovery.discover()).extracting(device -> device.id().value()).containsExactly("cpu");
    }

    private Path pciDevice(String slot, String type, String vendor, String device, String... drmNodes) throws IOException {
        Path pci = dir("sys/bus/pci/devices/" + slot);
        Files.writeString(pci.resolve("class"), type + "\n");
        Files.writeString(pci.resolve("vendor"), vendor + "\n");
        Files.writeString(pci.resolve("device"), device + "\n");
        for (String node : drmNodes) {
            dir("sys/bus/pci/devices/" + slot + "/drm/" + node);
        }
        return pci;
    }

    private Path dir(String path) throws IOException {
        return Files.createDirectories(root.resolve(path));
    }
}
