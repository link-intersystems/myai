package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.port.in.dashboard.SampleDeviceMetricsPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LlmDevicesPageSemiIntegrationTest {

    @TempDir
    private Path root;

    private final ContainerRuntimePortMock containers = new ContainerRuntimePortMock();
    private final ServiceHttpPortMock http = new ServiceHttpPortMock();

    @BeforeEach
    void aGpuAndThePlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Path gpu = Files.createDirectories(root.resolve("sys/bus/pci/devices/0000:03:00.0"));
        Files.createDirectories(gpu.resolve("drm/renderD128"));
        Files.writeString(gpu.resolve("class"), "0x030000");
        Files.writeString(gpu.resolve("vendor"), "0x1002");
        Files.writeString(gpu.resolve("device"), "0x7551");
        Files.writeString(gpu.resolve("product_name"), "AMD Radeon AI PRO R9700");
        Files.writeString(gpu.resolve("gpu_busy_percent"), "97");
        Files.writeString(gpu.resolve("mem_info_vram_used"), "32212254720");
        Files.writeString(gpu.resolve("mem_info_vram_total"), "34359738368");
        Path hwmon = Files.createDirectories(gpu.resolve("hwmon/hwmon2"));
        Files.writeString(hwmon.resolve("temp1_input"), "71000");
        Files.writeString(hwmon.resolve("power1_average"), "280000000");
        Files.writeString(hwmon.resolve("power1_cap"), "300000000");
        Files.writeString(hwmon.resolve("freq1_input"), "2350000000");
        Files.writeString(gpu.resolve("pp_dpm_sclk"), "0: 500Mhz\n1: 2350Mhz *\n2: 2500Mhz\n");
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void showsTheDevicesWithMetricsHistogramsAndTheirAssignedServices() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("ollama-rocm"), "name", List.of("Ollama GPU")));
            String location = created.headers().firstValue("Location").orElseThrow();
            String service = location.substring(location.indexOf("/services/"));
            HttpResponse<String> saved = myai.post(service, Map.of("service-name", List.of("Ollama GPU"), "service-devices", List.of("0000:03:00.0"),
                    "image", List.of("ollama/ollama:rocm"), "context-length", List.of("8192"), "parallel", List.of("1"),
                    "max-loaded-models", List.of("1"), "keep-alive", List.of("5m"), "kv-cache-type", List.of("f16")));
            assertThat(saved.statusCode()).isEqualTo(302);
            myai.bean(SampleDeviceMetricsPort.class).sample();

            String page = myai.get("/devices").body();

            assertThat(page).contains("AMD Radeon AI PRO R9700").contains("97%")
                    .contains("30.0 / 32.0 GB").contains("71 °C").contains("280 W").contains("2350 MHz").contains("style=\"height: 97%\"");
            assertThat(page).contains("<details class=\"card device\" data-device=\"0000:03:00.0\">")
                    .contains("<summary class=\"device-info\">").contains("data-cards=\"expand\"").contains("data-cards=\"collapse\"").contains("<span class=\"address\" title=\"PCI address\">0000:03:00.0</span>")
                    .contains("title=\"Load\"").contains("title=\"Memory\"").contains("title=\"Temperature\"").contains("title=\"Power\"").contains("title=\"Clock\"")
                    .contains("<span class=\"reading throttle unthrottled\" title=\"Not throttled\">")
                    .contains("title=\"Memory, last 5 minutes\"").contains("style=\"height: 94%\"").contains("title=\"Load, last 5 minutes\"").contains("title=\"Temperature, last 5 minutes\"").contains("title=\"Power, last 5 minutes\"")
                    .contains("title=\"Clock, last 5 minutes\"").contains("<div class=\"bars clock\"><span style=\"height: 94%\">")
                    .contains("data-histogram-toggle=\"clock\"")
                    .contains("style=\"height: 93%\"")
                    .contains("aria-label=\"Load\"")
                    .contains("data-histogram-toggle=\"memory\"").contains("data-histogram-toggle=\"load\"").contains("data-histogram-toggle=\"temperature\"").contains("data-histogram-toggle=\"power\"")
                    .contains("data-histogram=\"memory\"").contains("data-histogram=\"load\"").contains("data-histogram=\"temperature\"").contains("data-histogram=\"power\"")
                    .contains("<a href=\"" + service + "\">Ollama GPU</a>")
                    .doesNotContain("data-dialog=\"gpu-name-help\"");
            HttpResponse<String> cards = myai.get("/devices/cards");
            assertThat(cards.headers().firstValue("Cache-Control")).contains("no-store");
            assertThat(cards.body()).startsWith("<div class=\"device-cards\">").doesNotContain("<html");
        }
    }

    @Test
    void marksTheOnlineAssignedServicesAndListsThemFirst() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            String offline = service(myai, "aaa offline");
            String online = service(myai, "zzz online");
            myai.post(online + "/start", Map.of());

            String page = myai.get("/devices").body();

            assertThat(page).contains("<a href=\"" + online + "\">zzz online</a><span><span class=\"badge online\" title=\"Online: the service answers requests\"")
                    .contains("<a href=\"" + offline + "\">aaa offline</a><span><span class=\"badge offline\" title=\"Offline: the service is stopped\"");
            assertThat(page.indexOf("zzz online")).isLessThan(page.indexOf("aaa offline"));
        }
    }

    private String service(RunningMyai myai, String name) throws Exception {
        String service = myai.post("/services", Map.of("type", List.of("ollama-rocm"), "name", List.of(name)))
                .headers().firstValue("Location").orElseThrow();
        String path = service.substring(service.indexOf("/services/"));
        myai.post(path, Map.of("service-name", List.of(name), "service-devices", List.of("0000:03:00.0"),
                "image", List.of("ollama/ollama:rocm"), "context-length", List.of("8192"), "parallel", List.of("1"),
                "max-loaded-models", List.of("1"), "keep-alive", List.of("5m"), "kv-cache-type", List.of("f16")));
        return path;
    }

    @Test
    void offersHelpForAGpuWithoutAnIdentifiedName() throws Exception {
        Files.delete(root.resolve("sys/bus/pci/devices/0000:03:00.0/product_name"));
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            String page = myai.get("/devices").body();

            assertThat(page).contains("GPU 0x1002:0x7551").contains("data-dialog=\"gpu-name-help\"")
                    .contains("<dialog id=\"gpu-name-help\"").contains("sudo apt-get install pci.ids libdrm-common");
        }
    }
}
