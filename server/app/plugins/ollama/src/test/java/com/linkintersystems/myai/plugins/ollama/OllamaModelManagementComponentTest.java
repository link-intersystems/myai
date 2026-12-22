package com.linkintersystems.myai.plugins.ollama;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.CommandSite;
import com.linkintersystems.myai.plugin.api.InstalledModel;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ModelManagement;
import com.linkintersystems.myai.plugin.api.ModelProgress;
import java.util.List;
import org.junit.jupiter.api.Test;

class OllamaModelManagementComponentTest {

    private final ModelManagement ollama = (ModelManagement) new OllamaPlugin().llmServiceTypes().getFirst();
    private final LlmServiceConfig config = new LlmServiceConfig("s1", "Ollama",
            new OllamaPlugin().llmServiceTypes().getFirst().defaultSettings(), List.of());

    @Test
    void measuresTheModelStorageOfTheService() {
        assertThat(ollama.storagePath()).isEqualTo("/root/.ollama/models");
    }

    @Test
    void installsThroughThePullApiOfTheRunningServiceWithTheModelAsArgument() {
        List<String> command = ollama.installCommand(config, CommandSite.SERVICE, "qwen3:8b");

        assertThat(command).hasSize(6).startsWith("bash", "-c").endsWith("myai-models", "/root/.ollama/models/myai-pulls", "qwen3:8b");
        assertThat(command.get(2)).contains("request POST /api/pull", "marker_of \"$model\"").doesNotContain("ollama serve", "qwen3");
    }

    @Test
    void startsItsOwnServerInATaskContainerAndStopsItOnCancel() {
        String script = ollama.installCommand(config, CommandSite.TASK_CONTAINER, "qwen3:8b").get(2);

        assertThat(script).contains("OLLAMA_NOPRUNE=1 ollama serve", "trap 'kill \"$child\" 2>/dev/null; stop_serve; exit 143' TERM INT",
                "request POST /api/pull");
    }

    @Test
    void listsAndRemovesThroughTheApiOnBothSites() {
        for (CommandSite site : CommandSite.values()) {
            assertThat(ollama.listCommand(config, site).get(2)).contains("request GET /api/tags", "incomplete");
            assertThat(ollama.removeCommand(config, site, "qwen3:8b-128k")).last().isEqualTo("qwen3:8b-128k");
            assertThat(ollama.removeCommand(config, site, "qwen3:8b-128k").get(2)).contains("request DELETE /api/delete");
        }
    }

    @Test
    void listsTheTaggedModelsWithTheirSizesAndInterruptedPullsAsIncomplete() {
        String output = String.join("\n", "HTTP/1.0 200 OK", "Content-Type: application/json; charset=utf-8",
                "{\"models\":[{\"name\":\"qwen3:8b\",\"size\":5225388164},{\"name\":\"qwen3:8b-128k\",\"size\":5225388164},"
                        + "{\"name\":\"gpt-oss:20b\",\"size\":13780173734}]}",
                "incomplete gpt-oss:20b", "incomplete hf.co%2Funsloth%2Fqwen3:Q4_K_M");

        assertThat(ollama.installedModels(output)).containsExactly(
                new InstalledModel("qwen3:8b", 5225388164L, true),
                new InstalledModel("qwen3:8b-128k", 5225388164L, true),
                new InstalledModel("gpt-oss:20b", 13780173734L, false),
                new InstalledModel("hf.co/unsloth/qwen3:Q4_K_M", 0, false));
    }

    @Test
    void listsNothingForAnEmptyStorage() {
        assertThat(ollama.installedModels("HTTP/1.0 200 OK\n{\"models\":[]}")).isEmpty();
    }

    @Test
    void showsTheDownloadedShareOfTheLayerBeingPulled() {
        assertThat(ollama.installProgress("{\"status\":\"pulling 3e4cb1417446\",\"digest\":\"sha256:3e4c\",\"total\":2147483648,"
                + "\"completed\":805306368}")).contains(new ModelProgress(0.375, "pulling 3e4cb1417446 0.8 / 2.0 GB"));
    }

    @Test
    void showsTheStepsAroundTheDownload() {
        assertThat(ollama.installProgress("{\"status\":\"pulling manifest\"}")).contains(new ModelProgress(0, "pulling manifest"));
        assertThat(ollama.installProgress("{\"status\":\"writing manifest\"}")).contains(new ModelProgress(1, "writing manifest"));
        assertThat(ollama.installProgress("{\"status\":\"success\"}")).contains(new ModelProgress(1, "success"));
    }

    @Test
    void showsNoProgressForErrorsHeadersAndOtherOutput() {
        assertThat(ollama.installProgress("{\"error\":\"pull model manifest: file does not exist\"}")).isEmpty();
        assertThat(ollama.installProgress("HTTP/1.0 200 OK")).isEmpty();
        assertThat(ollama.installProgress("{broken")).isEmpty();
        assertThat(ollama.installProgress("bash: connect: Connection refused")).isEmpty();
    }

    @Test
    void acceptsOllamaModelNames() {
        assertThat(ollama.invalidModelName("qwen3-coder:30b")).isEmpty();
        assertThat(ollama.invalidModelName("hf.co/unsloth/Qwen3-8B-GGUF:Q4_K_M")).isEmpty();
    }

    @Test
    void rejectsNamesThatCouldEscapeTheScriptOrTheStorage() {
        assertThat(ollama.invalidModelName("")).contains("Enter a model name, e.g. qwen3-coder:30b");
        assertThat(ollama.invalidModelName("qwen\"; rm -rf /")).isPresent();
        assertThat(ollama.invalidModelName("../etc")).isPresent();
        assertThat(ollama.invalidModelName("a/../b")).isPresent();
        assertThat(ollama.invalidModelName("a%2Fb")).isPresent();
        assertThat(ollama.invalidModelName("x".repeat(201))).isPresent();
    }

    @Test
    void suggestsModelsToInstall() {
        assertThat(ollama.suggestedModels(config)).contains("qwen3-coder:30b", "devstral:24b");
    }

    @Test
    void tellsWhichModelsTheRunningServiceHoldsInMemory() {
        FakeOllama service = new FakeOllama();
        service.respond("GET /api/ps", "{\"models\":[{\"name\":\"qwen3:8b\",\"size\":200,\"size_vram\":150,\"context_length\":8192}]}");

        assertThat(ollama.loadedModels(service)).containsExactly("qwen3:8b");
    }
}
