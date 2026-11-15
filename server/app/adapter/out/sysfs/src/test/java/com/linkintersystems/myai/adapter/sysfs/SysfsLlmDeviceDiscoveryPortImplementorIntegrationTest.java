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
                new IntegratedGpus(Set.of("0x1002:0x13c0")),
                new GpuNameDatabases(root.resolve("share/amdgpu.ids"), root.resolve("share/pci.ids")));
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
    void namesGpusByProductNameOrMarksThePciIdAsUnidentifiedName() throws IOException {
        Path named = pciDevice("0000:03:00.0", "0x030000", "0x1002", "0x7551", "card1", "renderD128");
        Files.writeString(named.resolve("product_name"), "AMD Radeon AI PRO R9700\n");
        pciDevice("0000:07:00.0", "0x030000", "0x1002", "0x7551", "card2", "renderD129");

        assertThat(discovery.discover()).extracting(LlmDevice::name, LlmDevice::nameIdentified)
                .containsExactly(tuple("AMD Radeon AI PRO R9700", true), tuple("GPU 0x1002:0x7551", false), tuple("CPU", true));
    }

    @Test
    void namesAmdGpusFromAmdgpuIdsByDeviceAndRevision() throws IOException {
        pciDevice("0000:03:00.0", "0x030000", "0x1002", "0x7551", "card1", "renderD128");
        Files.writeString(dir("share").resolve("amdgpu.ids"), """
                # List of AMDGPU IDs
                1.0.0
                7551,	C1,	AMD Radeon AI PRO R9700S
                7551,	C0,	AMD Radeon AI PRO R9700
                """);
        pciIds();

        assertThat(discovery.discover().getFirst()).extracting(LlmDevice::name, LlmDevice::nameIdentified)
                .containsExactly("AMD Radeon AI PRO R9700", true);
    }

    @Test
    void namesGpusMissingInAmdgpuIdsByTheMarketingNameInPciIds() throws IOException {
        pciDevice("0000:03:00.0", "0x030000", "0x1002", "0x7551", "card1", "renderD128");
        pciDevice("0000:07:00.0", "0x030000", "0x10de", "0x2684", "card2", "renderD129");
        Files.writeString(dir("share").resolve("amdgpu.ids"), "1.0.0\n73BF,\tC1,\tAMD Radeon RX 6900 XT\n");
        pciIds();

        assertThat(discovery.discover()).extracting(LlmDevice::name)
                .containsExactly("Radeon AI PRO R9700", "AD102", "CPU");
    }

    @Test
    void marksGpusUnknownToPciIdsAsUnidentified() throws IOException {
        pciDevice("0000:03:00.0", "0x030000", "0x1002", "0x7552", "card1", "renderD128");
        pciIds();

        assertThat(discovery.discover().getFirst()).extracting(LlmDevice::name, LlmDevice::nameIdentified)
                .containsExactly("GPU 0x1002:0x7552", false);
    }

    @Test
    void skipsNonDisplayDevicesAndGpusWithoutARenderNode() throws IOException {
        pciDevice("0000:01:00.0", "0x010802", "0x1d97", "0x1602");
        pciDevice("0000:03:00.0", "0x030000", "0x1002", "0x7551", "card1");

        assertThat(discovery.discover()).extracting(device -> device.id().value()).containsExactly("cpu");
    }

    private void pciIds() throws IOException {
        Files.writeString(dir("share").resolve("pci.ids"), """
                # PCI ids
                1000  Broadcom / LSI
                \t7551  Not a GPU
                1002  Advanced Micro Devices, Inc. [AMD/ATI]
                \t73bf  Navi 21 [Radeon RX 6800/6800 XT / 6900 XT]
                \t\t7551 0001  Some subsystem
                \t7551  Navi 48 [Radeon AI PRO R9700]
                \t\t1002 0471  Radeon AI PRO R9700
                10de  NVIDIA Corporation
                \t2684  AD102
                C 03  Display controller
                \t00  VGA compatible controller
                """);
    }

    private Path pciDevice(String slot, String type, String vendor, String device, String... drmNodes) throws IOException {
        Path pci = dir("sys/bus/pci/devices/" + slot);
        Files.writeString(pci.resolve("class"), type + "\n");
        Files.writeString(pci.resolve("vendor"), vendor + "\n");
        Files.writeString(pci.resolve("device"), device + "\n");
        Files.writeString(pci.resolve("revision"), "0xc0\n");
        for (String node : drmNodes) {
            dir("sys/bus/pci/devices/" + slot + "/drm/" + node);
        }
        return pci;
    }

    private Path dir(String path) throws IOException {
        return Files.createDirectories(root.resolve(path));
    }
}
