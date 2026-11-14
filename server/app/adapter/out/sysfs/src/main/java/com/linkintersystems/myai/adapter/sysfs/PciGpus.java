package com.linkintersystems.myai.adapter.sysfs;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class PciGpus {

    private static final String DISPLAY_CLASS_PREFIX = "0x03";
    private static final String DEVICE_NODE_DIRECTORY = "/dev/dri/";

    private final Path pciDevices;
    private final IntegratedGpus integratedGpus;
    private final GpuNameSource names;
    private final SysfsFiles files;

    PciGpus(Path pciDevices, IntegratedGpus integratedGpus, GpuNameSource names, SysfsFiles files) {
        this.pciDevices = Objects.requireNonNull(pciDevices, "pciDevices");
        this.integratedGpus = Objects.requireNonNull(integratedGpus, "integratedGpus");
        this.names = Objects.requireNonNull(names, "names");
        this.files = Objects.requireNonNull(files, "files");
    }

    List<LlmDevice> gpus() {
        return files.list(pciDevices).stream()
                .filter(this::isDisplayController)
                .flatMap(device -> gpu(device).stream())
                .toList();
    }

    private boolean isDisplayController(Path device) {
        return files.read(device.resolve("class")).filter(type -> type.startsWith(DISPLAY_CLASS_PREFIX)).isPresent();
    }

    private Optional<LlmDevice> gpu(Path device) {
        List<String> nodes = deviceNodes(device);
        if (nodes.stream().noneMatch(node -> node.contains("renderD"))) {
            return Optional.empty();
        }
        LlmDeviceId id = new LlmDeviceId(device.getFileName().toString());
        LlmDeviceKind kind = kind(device);
        return Optional.of(names.nameOf(new PciDevice(device, files))
                .map(name -> new LlmDevice(id, kind, name, nodes, true))
                .orElseGet(() -> new LlmDevice(id, kind, pciIdName(device), nodes, false)));
    }

    private List<String> deviceNodes(Path device) {
        return files.list(device.resolve("drm")).stream()
                .map(node -> node.getFileName().toString())
                .filter(node -> node.matches("(card|renderD)\\d+"))
                .map(node -> DEVICE_NODE_DIRECTORY + node)
                .toList();
    }

    private LlmDeviceKind kind(Path device) {
        return integratedGpus.contains(pciId(device, "vendor"), pciId(device, "device"))
                ? LlmDeviceKind.INTEGRATED_GPU
                : LlmDeviceKind.DISCRETE_GPU;
    }

    private String pciIdName(Path device) {
        return "GPU " + pciId(device, "vendor") + ":" + pciId(device, "device");
    }

    private String pciId(Path device, String file) {
        return files.read(device.resolve(file)).orElse("unknown");
    }
}
