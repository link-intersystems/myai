package com.linkintersystems.dashboard;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServerGlanceTest {
    private static final long GIB = 1L << 30;
    private static final List<GpuService.Gpu> GPUS = List.of(gpu("card1", 10), gpu("card2", 80), gpu("card3", null));

    private static GpuService.Gpu gpu(String card, Integer busy) {
        return new GpuService.Gpu(card, null, null, busy, null, null, null, null, null, null, null);
    }

    private static OllamaService.ServerStatus ollama(List<OllamaService.LoadedModel> models) {
        return new OllamaService.ServerStatus("AI Main", "http://main", DashboardProperties.Api.OLLAMA, models, null,
                null, List.of(), null, List.of(), null);
    }

    private static OllamaService.LoadedModel model(String name, long vram, long context) {
        return new OllamaService.LoadedModel(name, 20 * GIB, vram, context, "30B", "Q4_K_M", null, null);
    }

    private static ContainerService.ContainerStatus container(String devices) {
        return new ContainerService.ContainerStatus("c", "running", null, OptionalInt.empty(), null, null, devices, null, null);
    }

    @Test
    void ollamaShowsItsModelsAndTheLoadOfTheGpusItIsSetTo() {
        var glance = ServerGlance.of(ollama(List.of(model("qwen3.8:27b", 20 * GIB, 131072))), container("0,2"), GPUS);

        assertEquals(List.of(new ServerGlance.Model("qwen3.8:27b", "20.00 GiB", "128K")), glance.models());
        assertEquals("20.00 GiB", glance.vram());
        assertFalse(glance.cpuOnly());
        assertEquals(List.of(new ServerGlance.GpuLoad("GPU 0", "10%"), new ServerGlance.GpuLoad("GPU 2", "—")),
                glance.gpus());
    }

    @Test
    void withoutSavedDevicesAllGpusAreShown() {
        var glance = ServerGlance.of(ollama(List.of(model("a", GIB, 4096))), null, GPUS);

        assertEquals(3, glance.gpus().size());
        assertEquals("4K", glance.models().getFirst().context());
    }

    @Test
    void cpuOnlyOrNothingInVramShowsTheCpu() {
        assertTrue(ServerGlance.of(ollama(List.of(model("a", GIB, 4096))), container("cpu"), GPUS).cpuOnly());
        var idle = ServerGlance.of(ollama(List.of()), null, GPUS);
        assertTrue(idle.cpuOnly());
        assertTrue(idle.models().isEmpty());
        assertTrue(ServerGlance.of(ollama(List.of(model("a", 0, 0))), null, GPUS).gpus().isEmpty());
    }

    @Test
    void strataShowsItsTelemetry() {
        var telemetry = new OllamaService.Telemetry("ready", "qwen/IQ3_S", 262144, 0, 4, 0, 0, 0, 0, 0, 0,
                List.of(new OllamaService.Device("R9700 #0", 30 * GIB, 32 * GIB, 95, 70, 280),
                        new OllamaService.Device("R9700 #1", 2 * GIB, 32 * GIB, 5, 40, 30)));
        var strata = new OllamaService.ServerStatus("Strata", "http://strata", DashboardProperties.Api.OPENAI,
                List.of(), null, null, List.of(), null, List.of(), telemetry);

        var glance = ServerGlance.of(strata, container(null), GPUS);

        assertEquals(List.of(new ServerGlance.Model("qwen/IQ3_S", "32.00 GiB", "256K")), glance.models());
        assertEquals(List.of(new ServerGlance.GpuLoad("R9700 #0", "95%"), new ServerGlance.GpuLoad("R9700 #1", "5%")),
                glance.gpus());
    }
}
