package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.port.in.dashboard.SampleDeviceMetricsPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import com.linkintersystems.myai.port.out.http.ServiceReadinessPortMock;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DashboardSemiIntegrationTest {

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
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void showsTheDevicesWithMetricsAndHistoryAndTheServicesWithTheirPanels() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("ollama-rocm"), "name", List.of("Ollama GPU")));
            String location = created.headers().firstValue("Location").orElseThrow();
            String service = location.substring(location.indexOf("/services/"));
            myai.post(service + "/start", Map.of());
            http.respond("GET", "http://c1:11434/api/tags", 200, "{\"models\":[{\"name\":\"qwen3:8b\",\"size\":5368709120}]}");
            http.respond("GET", "http://c1:11434/api/ps", 200, "{\"models\":[]}");
            myai.bean(SampleDeviceMetricsPort.class).sample();

            String page = myai.get("/").body();

            assertThat(page).contains("<base href=\"/services/\">").contains("AMD Radeon AI PRO R9700").contains("97%")
                    .contains("30.0 / 32.0 GB").contains("71 °C").contains("280 W").contains("style=\"height: 97%\"")
                    .contains("Ollama GPU").contains("qwen3:8b")
                    .doesNotContain("data-dialog=\"gpu-name-help\"");
            assertThat(page).contains("<details class=\"card device\" data-device=\"0000:03:00.0\">")
                    .contains("<summary class=\"device-info\">").contains("data-cards=\"expand\"").contains("data-cards=\"collapse\"").contains("<span class=\"address\" title=\"PCI address\">0000:03:00.0</span>")
                    .contains("title=\"Load\"").contains("title=\"Memory\"").contains("title=\"Temperature\"").contains("title=\"Power\"")
                    .contains("title=\"Memory, last 5 minutes\"").contains("style=\"height: 94%\"").contains("title=\"Load, last 5 minutes\"").contains("title=\"Temperature, last 5 minutes\"").contains("title=\"Power, last 5 minutes\"")
                    .contains("style=\"height: 93%\"")
                    .contains("aria-label=\"Load\"")
                    .contains("data-histogram-toggle=\"memory\"").contains("data-histogram-toggle=\"load\"").contains("data-histogram-toggle=\"temperature\"").contains("data-histogram-toggle=\"power\"")
                    .contains("data-histogram=\"memory\"").contains("data-histogram=\"load\"").contains("data-histogram=\"temperature\"").contains("data-histogram=\"power\"");
            String id = service.substring("/services/".length());
            assertThat(page).contains("(<span>Ollama (ROCm)</span>)</span>")
                    .contains("<span><span class=\"badge online\">online</span></span>")
                    .contains("action=\"" + id + "/stop\"")
                    .contains("<a class=\"details\" href=\"" + id + "/files\">files</a>")
                    .doesNotContain("data-dialog=\"devices-");
            HttpResponse<String> cards = myai.get("/dashboard/cards");
            assertThat(cards.headers().firstValue("Cache-Control")).contains("no-store");
            assertThat(cards.body()).startsWith("<div class=\"dashboard-cards\">").doesNotContain("<html");
        }
    }

    @Test
    void startsAndStopsAServiceAndShowsWhetherItIsOnlineStartingOrOffline() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("ollama-rocm"), "name", List.of("Ollama GPU")));
            String location = created.headers().firstValue("Location").orElseThrow();
            String id = location.substring(location.indexOf("/services/") + "/services/".length());
            assertThat(myai.get("/").body()).contains("class=\"badge offline\">offline</span>").contains("action=\"" + id + "/start\"");

            HttpResponse<String> started = myai.post("/services/" + id + "/start", Map.of("from", List.of("dashboard")));
            assertThat(started.headers().firstValue("Location")).hasValueSatisfying(back -> assertThat(back).endsWith("/"));
            myai.bean(ServiceReadinessPortMock.class).silence(URI.create("http://c1:11434"));
            assertThat(myai.get("/").body()).contains("class=\"badge starting\">starting</span>").contains("action=\"" + id + "/stop\"");
            myai.bean(ServiceReadinessPortMock.class).wakeUp(URI.create("http://c1:11434"));
            assertThat(myai.get("/").body()).contains("class=\"badge online\">online</span>");

            HttpResponse<String> stopped = myai.post("/services/" + id + "/stop", Map.of("from", List.of("dashboard")));
            assertThat(stopped.headers().firstValue("Location")).hasValueSatisfying(back -> assertThat(back).endsWith("/"));
            assertThat(myai.get("/").body()).contains("class=\"badge offline\">offline</span>");
        }
    }

    @Test
    void offersHelpForAGpuWithoutAnIdentifiedName() throws Exception {
        Files.delete(root.resolve("sys/bus/pci/devices/0000:03:00.0/product_name"));
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            String page = myai.get("/").body();

            assertThat(page).contains("GPU 0x1002:0x7551").contains("data-dialog=\"gpu-name-help\"")
                    .contains("<dialog id=\"gpu-name-help\"").contains("sudo apt-get install pci.ids libdrm-common");
        }
    }
}
