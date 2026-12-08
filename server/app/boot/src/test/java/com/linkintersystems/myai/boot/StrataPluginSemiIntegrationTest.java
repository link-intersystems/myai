package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePortMock;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.http.ServiceHttpPortMock;
import java.io.IOException;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StrataPluginSemiIntegrationTest {

    private static final String GPU0 = "0000:03:00.0";
    private static final String GPU1 = "0000:07:00.0";

    @TempDir
    private Path root;

    private final ContainerRuntimePortMock containers = new ContainerRuntimePortMock();
    private final ServiceHttpPortMock http = new ServiceHttpPortMock();

    @BeforeEach
    void bundleThePluginsAndTwoGpus() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        gpu(GPU0, "renderD128");
        gpu(GPU1, "renderD129");
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void configuresRolesForTheAssignedGpusAndRunsTheChosenModel() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            String service = add(myai);
            assertThat(myai.get(service).body()).contains("name=\"model\"").contains("value=\"qwen/IQ3_S\"").contains("set, leave empty to keep it");

            save(myai, service, Map.of("service-devices", List.of(GPU0, GPU1), "model", List.of("coder/IQ1_M")));
            assertThat(myai.get(service).body()).contains("GPU 0: ").contains("– Strata card 0").contains("GPU 1: ").contains("– Strata card 1").contains("name=\"role-" + GPU1 + "\"");
            save(myai, service, Map.of("service-devices", List.of(GPU0, GPU1), "model", List.of("coder/IQ1_M"),
                    "role-" + GPU0, List.of("helper"), "role-" + GPU1, List.of("main")));

            assertThat(myai.post(service + "/start", Map.of()).statusCode()).isEqualTo(302);
            ManagedContainer container = containers.containerOf(id(service)).orElseThrow();
            assertThat(containers.specOf(container).environment()).containsEntry("FAMILY", "coder").containsEntry("MODEL", "IQ1_M")
                    .containsEntry("GPU_ROLES", "0=helper,1=main").containsKey("API_KEY");
            assertThat(containers.specOf(container).deviceNodes()).containsExactly("/dev/kfd", "/dev/dri/renderD128", "/dev/dri/renderD129");
        }
    }

    @Test
    void showsTheTelemetryOfTheRunningServiceAuthenticatedWithItsApiKey() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            String service = add(myai);
            save(myai, service, Map.of("service-devices", List.of(GPU0), "api-key", List.of("k3y")));
            myai.post(service + "/start", Map.of());
            http.respond("GET", "http://c1:8080/v1/telemetry", 200, "{\"instance\":{\"state\":\"ready\"},\"model\":{\"id\":\"qwen\",\"context\":65536},"
                    + "\"devices\":[{\"name\":\"R9700\",\"mem_used\":32212254720,\"mem_total\":34359738368,\"util\":97,\"temp\":71,\"power\":280}]}");

            assertThat(myai.get(service).body()).contains("State ready").contains("<div class=\"telemetry-row\">")
                    .contains("<span class=\"name\" title=\"R9700\">R9700</span>").contains("title=\"Memory\"")
                    .contains("30.0 / 32.0 GB").contains("97%").contains("71 °C").contains("280 W").doesNotContain("<th>VRAM</th>");
            assertThat(http.headers()).contains(Map.of("Authorization", "Bearer k3y"));
        }
    }

    @Test
    void showsTheExpertsInVramInTheServiceMessages() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            String service = add(myai);
            save(myai, service, Map.of("service-devices", List.of(GPU0), "api-key", List.of("k3y")));
            myai.post(service + "/start", Map.of());
            http.respond("GET", "http://c1:8080/v1/telemetry", 200, "{\"instance\":{\"state\":\"ready\"},\"model\":{\"id\":\"qwen\",\"context\":65536}}");
            http.respond("GET", "http://c1:8080/metrics", 200, "{\"engine\":{\"expert_slots\":3872,\"experts\":24576}}");

            assertThat(myai.get("/").body()).contains("Service messages").contains("Experts in VRAM 3872 / 24576");
        }
    }

    @Test
    void showsTheActiveRequestsWithTheirContextFillInTheServiceMessages() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            String service = add(myai);
            save(myai, service, Map.of("service-devices", List.of(GPU0), "api-key", List.of("k3y")));
            myai.post(service + "/start", Map.of());
            http.respond("GET", "http://c1:8080/v1/telemetry", 200, "{\"instance\":{\"state\":\"ready\"},\"model\":{\"id\":\"qwen\",\"context\":65536},"
                    + "\"work\":{\"slots\":[{\"slot\":0,\"state\":\"decoding\",\"held_tokens\":16384}],"
                    + "\"requests\":[{\"id\":\"3f2a9c1e\",\"state\":\"decoding\",\"slot\":0,\"prompt_tokens\":16000}]}}");
            http.respond("GET", "http://c1:8080/metrics", 200, "{\"engine\":{}}");

            assertThat(myai.get("/").body()).contains("Service messages").contains("Request 3f2a9c1e decoding · context 16384 / 65536 (25 %)");
        }
    }

    private String add(RunningMyai myai) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of("strata"), "name", List.of("Strata")));
        String location = created.headers().firstValue("Location").orElseThrow();
        return location.substring(location.indexOf("/services/"));
    }

    private void save(RunningMyai myai, String service, Map<String, List<String>> fields) throws Exception {
        Map<String, List<String>> form = new HashMap<>(Map.of("service-name", List.of("Strata"),
                "image", List.of("ghcr.io/niko1221/strata:0.2.2-rocm-gfx120x"), "model", List.of("qwen/IQ3_S"),
                "context", List.of("65536"), "parallel", List.of("0")));
        form.putAll(fields);
        assertThat(myai.post(service, form).statusCode()).isEqualTo(302);
    }

    private LlmServiceId id(String service) {
        return new LlmServiceId(service.substring("/services/".length()));
    }

    private void gpu(String slot, String renderNode) throws IOException {
        Path gpu = Files.createDirectories(root.resolve("sys/bus/pci/devices/" + slot));
        Files.createDirectories(gpu.resolve("drm/" + renderNode));
        Files.writeString(gpu.resolve("class"), "0x030000");
        Files.writeString(gpu.resolve("vendor"), "0x1002");
        Files.writeString(gpu.resolve("device"), "0x7551");
    }
}
