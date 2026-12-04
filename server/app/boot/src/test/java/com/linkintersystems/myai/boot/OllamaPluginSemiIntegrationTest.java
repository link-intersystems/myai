package com.linkintersystems.myai.boot;

import static org.assertj.core.api.Assertions.assertThat;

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

class OllamaPluginSemiIntegrationTest {

    @TempDir
    private Path root;

    private final ContainerRuntimePortMock containers = new ContainerRuntimePortMock();
    private final ServiceHttpPortMock http = new ServiceHttpPortMock();

    @BeforeEach
    void bundleTheBuiltPlugins() throws IOException {
        new BuiltPlugins().copyTo(root.resolve("bundled"));
        Files.createDirectories(root.resolve("proc"));
    }

    @Test
    void offersBothOllamaTypesAndRendersTheirSettingsWithThymeleaf() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            assertThat(myai.get("/services").body()).contains("Ollama (ROCm)").contains("Ollama (Vulkan)");

            String service = add(myai, "ollama-vulkan", "GPU");

            assertThat(myai.get(service).body()).contains("name=\"context-length\"").contains("value=\"65536\"")
                    .contains("ollama/ollama:0.40.16");
        }
    }

    @Test
    void showsTheModelsOfTheRunningServiceAndActsOnThem() throws Exception {
        try (RunningMyai myai = new RunningMyai(root, containers, http)) {
            String service = add(myai, "ollama-rocm", "CPU");
            myai.post(service + "/start", Map.of());
            http.respond("GET", "http://c1:11434/api/tags", 200, "{\"models\":[{\"name\":\"qwen3:8b\",\"size\":5368709120}]}");
            http.respond("GET", "http://c1:11434/api/ps", 200,
                    "{\"models\":[{\"name\":\"qwen3:8b\",\"size\":100,\"size_vram\":0,\"context_length\":4096}]}");
            http.respond("POST", "http://c1:11434/api/generate", 200, "{}");

            String page = myai.get(service).body();
            assertThat(page).contains("qwen3:8b").contains("5.0 GB").contains("0%").contains("4096")
                    .contains("action=\"" + service.substring("/services/".length()) + "/actions/unload\"");

            assertThat(myai.get(service + "/panel").body()).contains("qwen3:8b").doesNotContain("data-live");
            assertThat(page).contains("data-copy=\"qwen3:8b\"").contains("/myai-assets/copy.js");
            assertThat(page).contains("data-derive=\"name\"").contains("data-base=\"qwen3:8b\"").contains("/myai-assets/derive-name.js");

            HttpResponse<String> unloaded = myai.post(service + "/actions/unload", Map.of("model", List.of("qwen3:8b")));
            assertThat(unloaded.statusCode()).isEqualTo(302);
            assertThat(http.requests()).contains("POST http://c1:11434/api/generate {\"model\":\"qwen3:8b\",\"keep_alive\":0}");
        }
    }

    private String add(RunningMyai myai, String type, String name) throws Exception {
        HttpResponse<String> created = myai.post("/services", Map.of("type", List.of(type), "name", List.of(name)));
        String location = created.headers().firstValue("Location").orElseThrow();
        return location.substring(location.indexOf("/services/"));
    }
}
