package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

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
    void showsTheServicesWithTheirSummaryAndTheTelemetryOfTheirAssignedDevices() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("ollama-rocm"), "name", List.of("Ollama GPU")));
            String location = created.headers().firstValue("Location").orElseThrow();
            String service = location.substring(location.indexOf("/services/"));
            myai.post(service, Map.of("service-name", List.of("Ollama GPU"), "service-devices", List.of("0000:03:00.0"),
                    "image", List.of("ollama/ollama:rocm"), "context-length", List.of("8192"), "parallel", List.of("1"),
                    "max-loaded-models", List.of("1"), "keep-alive", List.of("5m"), "kv-cache-type", List.of("f16")));
            myai.post(service + "/start", Map.of());
            http.respond("GET", "http://c1:11434/api/tags", 200, "{\"models\":[{\"name\":\"qwen3:8b\",\"size\":5368709120}]}");
            http.respond("GET", "http://c1:11434/api/ps", 200, "{\"models\":[{\"name\":\"qwen3:8b\",\"size\":100,\"size_vram\":100,\"context_length\":4096}]}");

            String page = myai.get("/").body();

            assertThat(page).contains("<base href=\"/services/\">").contains("Ollama GPU").contains("qwen3:8b")
                    .doesNotContain("data-device=").doesNotContain("data-histogram")
                    .contains(">GPU 0: AMD Radeon AI PRO R9700</span>").contains("class=\"mini-histogram load\"").contains("class=\"mini-histogram memory\"").contains("97%").contains("30.0 / 32.0 GB")
                    .doesNotContain("Install a model").doesNotContain("actions/unload");
            String id = service.substring("/services/".length());
            assertThat(page).contains("– <span>Ollama (ROCm)</span></span>")
                    .contains("class=\"badge online\"").contains("title=\"Online: the service answers requests\"")
                    .contains("action=\"" + id + "/stop\"")
                    .contains("<a class=\"icon-button\" href=\"" + id + "/files\" title=\"Files\"")
                    .doesNotContain("data-dialog=\"devices-");
            HttpResponse<String> cards = myai.get("/dashboard/cards");
            assertThat(cards.headers().firstValue("Cache-Control")).contains("no-store");
            assertThat(cards.body()).startsWith("<div class=\"dashboard-cards\">").doesNotContain("<html");
        }
    }

    @Test
    void showsTheDeviceTelemetryOnlyForRunningServices() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("ollama-rocm"), "name", List.of("Ollama GPU")));
            String location = created.headers().firstValue("Location").orElseThrow();
            String service = location.substring(location.indexOf("/services/"));
            myai.post(service, Map.of("service-name", List.of("Ollama GPU"), "service-devices", List.of("0000:03:00.0"),
                    "image", List.of("ollama/ollama:rocm"), "context-length", List.of("8192"), "parallel", List.of("1"),
                    "max-loaded-models", List.of("1"), "keep-alive", List.of("5m"), "kv-cache-type", List.of("f16")));

            assertThat(myai.get("/").body()).contains(">GPU 0: AMD Radeon AI PRO R9700</span>")
                    .doesNotContain("mini-histogram").doesNotContain("30.0 / 32.0 GB");

            myai.post(service + "/start", Map.of());

            assertThat(myai.get("/").body()).contains(">GPU 0: AMD Radeon AI PRO R9700</span>")
                    .contains("class=\"mini-histogram load\"").contains("30.0 / 32.0 GB");
        }
    }

    @Test
    void loadsTheScriptThatSwitchesTheLlmProfileFromTheHeader() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            String page = myai.get("/").body();

            assertThat(page).contains("data-switch-profile").contains("src=\"/myai-assets/profile-switch.js\"");
        }
    }

    @Test
    void startsAndStopsAServiceAndShowsWhetherItIsOnlineStartingOrOffline() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("ollama-rocm"), "name", List.of("Ollama GPU")));
            String location = created.headers().firstValue("Location").orElseThrow();
            String id = location.substring(location.indexOf("/services/") + "/services/".length());
            assertThat(myai.get("/").body()).contains("class=\"badge offline\"").contains("action=\"" + id + "/start\"");

            HttpResponse<String> started = myai.post("/services/" + id + "/start", Map.of("from", List.of("dashboard")));
            assertThat(started.headers().firstValue("Location")).hasValueSatisfying(back -> assertThat(back).endsWith("/"));
            myai.bean(ServiceReadinessPortMock.class).silence(URI.create("http://c1:11434"));
            assertThat(myai.get("/").body()).contains("class=\"badge starting\"").contains("action=\"" + id + "/stop\"");
            myai.bean(ServiceReadinessPortMock.class).wakeUp(URI.create("http://c1:11434"));
            assertThat(myai.get("/").body()).contains("class=\"badge online\"");

            HttpResponse<String> stopped = myai.post("/services/" + id + "/stop", Map.of("from", List.of("dashboard")));
            assertThat(stopped.headers().firstValue("Location")).hasValueSatisfying(back -> assertThat(back).endsWith("/"));
            assertThat(myai.get("/").body()).contains("class=\"badge offline\"");
        }
    }

    @Test
    void startsAndStopsAServiceFromTheLlmServicesPageAndReturnsThere() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("ollama-rocm"), "name", List.of("Ollama GPU")));
            String location = created.headers().firstValue("Location").orElseThrow();
            String id = location.substring(location.indexOf("/services/") + "/services/".length());
            assertThat(myai.get("/services").body()).contains("action=\"/services/" + id + "/start\"");

            HttpResponse<String> started = myai.post("/services/" + id + "/start", Map.of("from", List.of("services")));
            assertThat(started.headers().firstValue("Location")).hasValueSatisfying(back -> assertThat(back).endsWith("/services"));
            assertThat(myai.get("/services").body()).contains("action=\"/services/" + id + "/stop\"");

            HttpResponse<String> stopped = myai.post("/services/" + id + "/stop", Map.of("from", List.of("services")));
            assertThat(stopped.headers().firstValue("Location")).hasValueSatisfying(back -> assertThat(back).endsWith("/services"));
            assertThat(myai.get("/services").body()).contains("action=\"/services/" + id + "/start\"");
        }
    }
}
