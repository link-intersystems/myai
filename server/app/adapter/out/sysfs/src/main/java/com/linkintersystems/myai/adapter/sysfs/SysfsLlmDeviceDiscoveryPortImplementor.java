package com.linkintersystems.myai.adapter.sysfs;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.port.out.device.LlmDeviceDiscoveryPort;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

public final class SysfsLlmDeviceDiscoveryPortImplementor implements LlmDeviceDiscoveryPort {

    private final Path sysRoot;
    private final Path procRoot;
    private final IntegratedGpus integratedGpus;

    public SysfsLlmDeviceDiscoveryPortImplementor(Path sysRoot, Path procRoot, IntegratedGpus integratedGpus) {
        this.sysRoot = Objects.requireNonNull(sysRoot, "sysRoot");
        this.procRoot = Objects.requireNonNull(procRoot, "procRoot");
        this.integratedGpus = Objects.requireNonNull(integratedGpus, "integratedGpus");
    }

    @Override
    public List<LlmDevice> discover() {
        SysfsFiles files = new SysfsFiles();
        List<LlmDevice> gpus = new PciGpus(sysRoot.resolve("bus/pci/devices"), integratedGpus, files).gpus();
        LlmDevice cpu = new ProcCpu(procRoot.resolve("cpuinfo"), files).cpu();
        return Stream.concat(gpus.stream(), Stream.of(cpu)).toList();
    }
}
