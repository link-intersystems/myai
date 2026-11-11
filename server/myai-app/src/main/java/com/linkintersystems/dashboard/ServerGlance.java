package com.linkintersystems.dashboard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * What a collapsed server card shows: its loaded models with their VRAM and context, the VRAM in use, and the load
 * of the GPUs it runs on. Strata reports its GPUs itself; for an Ollama server they are read from sysfs: the cards
 * its container is set to use, none when it is CPU-only or no loaded model is in VRAM, else all of them.
 */
public record ServerGlance(List<Model> models, String vram, boolean cpuOnly, List<GpuLoad> gpus) {
    public record Model(String name, String vram, String context) {
    }

    public record GpuLoad(String name, String load) {
    }

    public static ServerGlance of(OllamaService.ServerStatus server, ContainerService.ContainerStatus container,
                                  List<GpuService.Gpu> gpus) {
        var telemetry = server.telemetry();
        if (telemetry != null) {
            var models = telemetry.model() == null || telemetry.model().isBlank() ? List.<Model>of()
                    : List.of(new Model(telemetry.model(), server.getVram(), context(telemetry.context())));
            var loads = telemetry.devices().stream()
                    .map(device -> new GpuLoad(device.name(), device.util() + "%")).toList();
            return new ServerGlance(models, server.getVram(), false, loads);
        }

        var models = server.models().stream()
                .map(m -> new Model(m.name(), m.getVramLabel(), context(m.context()))).toList();
        var vram = server.isVramReported() ? server.getVram() : null;
        if (!server.isOllama()) {
            return new ServerGlance(models, vram, false, List.of());
        }
        var inVram = server.models().stream().anyMatch(m -> m.vram() > 0);
        if ((container != null && container.isCpuOnly()) || !inVram) {
            return new ServerGlance(models, vram, true, List.of());
        }
        var loads = new ArrayList<GpuLoad>();
        var devices = container != null ? container.devices() : null;
        for (int i = 0; i < gpus.size(); i++) {
            if (devices == null || Arrays.asList(devices.split(",")).contains(String.valueOf(i))) {
                var gpu = gpus.get(i);
                loads.add(new GpuLoad("GPU " + i, gpu.busyPercent() != null ? gpu.busyPercent() + "%" : "—"));
            }
        }
        return new ServerGlance(models, vram, false, loads);
    }

    private static String context(long tokens) {
        if (tokens <= 0) return "—";
        return tokens % 1024 == 0 ? tokens / 1024 + "K" : String.format(Locale.ROOT, "%,d", tokens);
    }
}
