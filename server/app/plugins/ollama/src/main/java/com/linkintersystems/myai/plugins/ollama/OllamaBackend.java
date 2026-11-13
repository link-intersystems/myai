package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.LlmDevice;
import com.linkintersystems.myai.plugin.api.LlmDeviceKind;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.util.List;
import java.util.Map;

enum OllamaBackend {

    ROCM("ollama-rocm", "Ollama (ROCm)", "ollama/ollama:0.40.16-rocm") {
        @Override
        void passDevices(ContainerSpec.Builder spec, List<LlmDevice> gpus) {
            if (gpus.isEmpty()) {
                spec.environment("ROCR_VISIBLE_DEVICES", "-1");
                return;
            }
            spec.deviceNode("/dev/kfd");
            renderNodes(gpus).forEach(spec::deviceNode);
        }
    },
    VULKAN("ollama-vulkan", "Ollama (Vulkan)", "ollama/ollama:0.40.16") {
        @Override
        void passDevices(ContainerSpec.Builder spec, List<LlmDevice> gpus) {
            if (gpus.isEmpty()) {
                spec.environment("GGML_VK_VISIBLE_DEVICES", "-1");
                return;
            }
            renderNodes(gpus).forEach(spec::deviceNode);
        }
    };

    private final String typeId;
    private final String displayName;
    private final String defaultImage;

    OllamaBackend(String typeId, String displayName, String defaultImage) {
        this.typeId = typeId;
        this.displayName = displayName;
        this.defaultImage = defaultImage;
    }

    TypeId typeId() {
        return new TypeId(typeId);
    }

    String displayName() {
        return displayName;
    }

    Settings defaultSettings() {
        return new Settings(Map.of(OllamaSettings.IMAGE, defaultImage, OllamaSettings.CONTEXT_LENGTH, "65536",
                OllamaSettings.PARALLEL, "1", OllamaSettings.MAX_LOADED_MODELS, "2", OllamaSettings.KEEP_ALIVE, "30m",
                OllamaSettings.FLASH_ATTENTION, "true", OllamaSettings.KV_CACHE_TYPE, "f16"), Map.of());
    }

    abstract void passDevices(ContainerSpec.Builder spec, List<LlmDevice> gpus);

    void passAssignedDevices(ContainerSpec.Builder spec, List<LlmDevice> assigned) {
        passDevices(spec, assigned.stream().filter(device -> device.kind() != LlmDeviceKind.CPU).toList());
    }

    List<String> renderNodes(List<LlmDevice> gpus) {
        return gpus.stream().flatMap(gpu -> gpu.deviceNodes().stream()).filter(node -> node.contains("/renderD")).toList();
    }
}
