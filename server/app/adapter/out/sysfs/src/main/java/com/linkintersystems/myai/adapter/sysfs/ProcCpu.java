package com.linkintersystems.myai.adapter.sysfs;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

final class ProcCpu {

    private static final String MODEL_NAME = "model name";

    private final Path cpuInfo;
    private final SysfsFiles files;

    ProcCpu(Path cpuInfo, SysfsFiles files) {
        this.cpuInfo = Objects.requireNonNull(cpuInfo, "cpuInfo");
        this.files = Objects.requireNonNull(files, "files");
    }

    LlmDevice cpu() {
        return new LlmDevice(LlmDeviceId.CPU, LlmDeviceKind.CPU, modelName(), List.of());
    }

    private String modelName() {
        return files.read(cpuInfo).stream()
                .flatMap(String::lines)
                .filter(line -> line.startsWith(MODEL_NAME))
                .map(line -> line.substring(line.indexOf(':') + 1).strip())
                .findFirst()
                .orElse("CPU");
    }
}
