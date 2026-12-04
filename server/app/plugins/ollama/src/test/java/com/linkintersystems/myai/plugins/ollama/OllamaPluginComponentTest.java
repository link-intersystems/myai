package com.linkintersystems.myai.plugins.ollama;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.linkintersystems.myai.plugin.api.ActionResult;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
import com.linkintersystems.myai.plugin.api.LlmDevice;
import com.linkintersystems.myai.plugin.api.LlmDeviceKind;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.ServiceListener;
import com.linkintersystems.myai.plugin.api.ServicePanel;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;

class OllamaPluginComponentTest {

    private static final LlmDevice GPU0 = new LlmDevice("0000:03:00.0", LlmDeviceKind.DISCRETE_GPU, "R9700",
            List.of("/dev/dri/card1", "/dev/dri/renderD128"), false);
    private static final LlmDevice GPU1 = new LlmDevice("0000:07:00.0", LlmDeviceKind.DISCRETE_GPU, "R9700",
            List.of("/dev/dri/card2", "/dev/dri/renderD129"), false);
    private static final LlmDevice CPU = new LlmDevice("cpu", LlmDeviceKind.CPU, "CPU", List.of(), false);

    private static final String DIGEST = "ab".repeat(32);
    private static final String BLOB = "/root/.ollama/models/blobs/sha256-" + "cd".repeat(32);
    private static final String SHOWN_BF16 = "{\"modelfile\":\"# Modelfile\\nFROM " + BLOB + "\\nTEMPLATE x\\n\","
            + "\"template\":\"{{ .Prompt }}\",\"parser\":\"qwen3\","
            + "\"parameters\":\"stop                           \\\"<|im_end|>\\\"\\ntemperature                    0.6\"}";

    private final List<LlmServiceType> types = new OllamaPlugin().llmServiceTypes();
    private final ManagedLlmServiceType rocm = type("ollama-rocm");
    private final ManagedLlmServiceType vulkan = type("ollama-vulkan");
    private final FakeOllama ollama = new FakeOllama();
    private final RecordingPageContext page = new RecordingPageContext();

    @Test
    void providesARocmAndAVulkanTypeOnStockImages() {
        assertThat(types).extracting(LlmServiceType::displayName).containsExactly("Ollama (ROCm)", "Ollama (Vulkan)");
        assertThat(rocm.defaultSettings().get("image")).contains("ollama/ollama:0.40.16-rocm");
        assertThat(vulkan.defaultSettings().get("image")).contains("ollama/ollama:0.40.16");
    }

    @Test
    void rocmGetsTheKfdAndOnlyTheAssignedGpusRenderNodes() {
        ContainerSpec spec = rocm.containerSpec(config(rocm.defaultSettings(), GPU1, CPU));

        assertThat(spec.deviceNodes()).containsExactly("/dev/kfd", "/dev/dri/renderD129");
        assertThat(spec.environment()).containsEntry("OLLAMA_HOST", "0.0.0.0:11434").containsEntry("OLLAMA_CONTEXT_LENGTH", "65536")
                .containsEntry("OLLAMA_FLASH_ATTENTION", "1").doesNotContainKey("ROCR_VISIBLE_DEVICES");
        assertThat(spec.apiPort()).isEqualTo(11434);
        assertThat(spec.stopTimeout()).isEqualTo(Duration.ofSeconds(30));
    }

    @Test
    void vulkanGetsOnlyTheAssignedGpusRenderNodes() {
        ContainerSpec spec = vulkan.containerSpec(config(vulkan.defaultSettings(), GPU0, GPU1));

        assertThat(spec.deviceNodes()).containsExactly("/dev/dri/renderD128", "/dev/dri/renderD129");
    }

    @Test
    void runsOnTheCpuWhenNoGpuIsAssigned() {
        assertThat(rocm.containerSpec(config(rocm.defaultSettings(), CPU)).environment()).containsEntry("ROCR_VISIBLE_DEVICES", "-1");
        assertThat(rocm.containerSpec(config(rocm.defaultSettings(), CPU)).deviceNodes()).isEmpty();
        assertThat(vulkan.containerSpec(config(vulkan.defaultSettings())).environment()).containsEntry("GGML_VK_VISIBLE_DEVICES", "-1");
    }

    @Test
    void keepsModelsInAVolumeOrInTheConfiguredHostPath() {
        assertThat(rocm.containerSpec(config(rocm.defaultSettings())).volumes())
                .singleElement().satisfies(volume -> assertThat(volume.target()).isEqualTo("/root/.ollama/models"));

        ContainerSpec onHost = rocm.containerSpec(config(rocm.defaultSettings().with("models-path", "/ai/models/ollama-gpu")));
        assertThat(onHost.volumes()).isEmpty();
        assertThat(onHost.hostMounts()).singleElement().satisfies(mount -> {
            assertThat(mount.hostPath()).isEqualTo("/ai/models/ollama-gpu");
            assertThat(mount.target()).isEqualTo("/root/.ollama/models");
        });
    }

    @Test
    void savesValidSettingsAndShowsErrorsForInvalidOnes() {
        SubmitResult saved = rocm.settingsPage().submit(config(rocm.defaultSettings()), form(Map.of("context-length", "131072")), page);
        assertThat(saved).isInstanceOfSatisfying(SubmitResult.Saved.class, result -> {
            assertThat(result.settings().get("context-length")).contains("131072");
            assertThat(result.settings().get("flash-attention")).contains("false");
        });

        SubmitResult invalid = rocm.settingsPage().submit(config(rocm.defaultSettings()),
                form(Map.of("context-length", "lots", "models-path", "relative/path")), page);
        assertThat(invalid).isInstanceOf(SubmitResult.Invalid.class);
        assertThat(page.variables().get("errors")).asInstanceOf(InstanceOfAssertFactories.LIST).hasSize(2);
    }

    @Test
    void listsTheInstalledModelsAsAvailable() {
        ollama.respond("GET /api/tags", "{\"models\":[{\"name\":\"qwen3:8b\",\"size\":5},{\"name\":\"gpt-oss:20b\",\"size\":9}]}");

        assertThat(rocm.availableModels(config(rocm.defaultSettings()), ollama)).containsExactly("qwen3:8b", "gpt-oss:20b");
    }

    @Test
    void showsInstalledAndLoadedModelsWithTheirGpuShare() {
        ollama.respond("GET /api/tags", "{\"models\":[{\"name\":\"qwen3:8b\",\"size\":5}]}");
        ollama.respond("GET /api/ps", "{\"models\":[{\"name\":\"qwen3:8b\",\"size\":200,\"size_vram\":150,\"context_length\":8192}]}");

        ((ServicePanel) rocm).renderPanel(config(rocm.defaultSettings()), ollama, page);

        assertThat(page.variables().get("loaded")).asInstanceOf(InstanceOfAssertFactories.LIST).singleElement()
                .satisfies(model -> assertThat(((LoadedModel) model).gpuPercent()).isEqualTo(75));
        assertThat(page.variables()).containsEntry("serviceId", "s1")
                .containsEntry("contextLengths", List.of("32768", "65536", "98304", "131072", "163840", "196608", "229376", "262144",
                        "327680", "393216", "458752", "524288"));
    }

    @Test
    void summarizesOnlyItsLoadedModels() {
        ollama.respond("GET /api/ps", "{\"models\":[{\"name\":\"qwen3:8b\",\"size\":200,\"size_vram\":150,\"context_length\":8192}]}");

        assertThat(((ServicePanel) rocm).renderSummary(config(rocm.defaultSettings()), ollama, page)).map(Html::value).contains("summary");
        assertThat(page.variables()).containsOnlyKeys("loaded");
    }

    @Test
    void deletesLoadsUnloadsAndCreatesContextVariants() {
        ollama.respond("DELETE /api/delete", "{}");
        ollama.respond("POST /api/generate", "{\"done\":true}");
        ollama.respond("POST /api/create", "{\"status\":\"success\"}");

        assertThat(act("delete", Map.of("model", "qwen3:8b")).success()).isTrue();
        assertThat(act("unload", Map.of("model", "qwen3:8b")).success()).isTrue();
        assertThat(act("load", Map.of("model", "qwen3:8b")).success()).isTrue();
        await().atMost(Duration.ofSeconds(5)).until(() -> ollama.requests().size() == 3);
        assertThat(act("variant", Map.of("model", "qwen3:8b", "name", "qwen3:8b-128k", "context-length", "131072")).success()).isTrue();
        await().atMost(Duration.ofSeconds(5)).until(() -> ollama.requests().size() == 4);

        assertThat(ollama.requests()).containsExactly(
                "DELETE /api/delete {\"model\":\"qwen3:8b\"}",
                "POST /api/generate {\"model\":\"qwen3:8b\",\"keep_alive\":0}",
                "POST /api/generate {\"model\":\"qwen3:8b\",\"keep_alive\":\"30m\"}",
                "POST /api/create {\"model\":\"qwen3:8b-128k\",\"from\":\"qwen3:8b\",\"stream\":true,\"parameters\":{\"num_ctx\":131072}}");
    }

    @Test
    void quantizesAVariantWithLlamaCppAndCreatesItFromTheQuantizedFile() {
        ollama.respond("POST /api/show", SHOWN_BF16);
        ollama.respond("POST /api/create", "{\"status\":\"success\"}");
        page.answerTasks(0, List.of("[   1/   2]  blk.0.attn_k.weight - converting to q8_0", "myai-hashing", "myai-quantized sha256:" + DIGEST));

        assertThat(act("variant", Map.of("model", "qwen4:35b-a3b-bf16", "name", "qwen4:35b-q8", "quantize", "q8_0",
                "context-length", "65536")).success()).isTrue();
        await().atMost(Duration.ofSeconds(5)).until(() -> ollama.requests().size() == 2);

        ContainerSpec task = page.tasks().getFirst();
        assertThat(task.image()).isEqualTo("ghcr.io/ggml-org/llama.cpp:full");
        assertThat(task.entrypoint()).startsWith("sh", "-c").contains(BLOB, "Q8_0", "/root/.ollama/models/blobs");
        assertThat(task.entrypoint().get(2)).contains("--allow-requantize");
        assertThat(task.volumes()).extracting(volume -> volume.name() + ":" + volume.target()).containsExactly("models:/root/.ollama/models");
        assertThat(ollama.requests()).containsExactly(
                "POST /api/show {\"model\":\"qwen4:35b-a3b-bf16\"}",
                "POST /api/create {\"model\":\"qwen4:35b-q8\",\"stream\":true,\"files\":{\"model.gguf\":\"sha256:" + DIGEST + "\"},"
                        + "\"parser\":\"qwen3\",\"template\":\"{{ .Prompt }}\",\"parameters\":{\"stop\":[\"<|im_end|>\"],"
                        + "\"temperature\":0.6,\"num_ctx\":65536}}");
    }

    @Test
    void quantizesWithTheConfiguredLlamaCppImageIntoTheModelsHostPath() {
        ollama.respond("POST /api/show", SHOWN_BF16);
        ollama.respond("POST /api/create", "{\"status\":\"success\"}");
        page.answerTasks(0, List.of("myai-quantized sha256:" + DIGEST));
        Settings settings = rocm.defaultSettings().with("quantize-image", "ghcr.io/ggml-org/llama.cpp:full-b9000")
                .with("models-path", "/srv/ollama");

        ((ServicePanel) rocm).act(config(settings), "variant",
                actionForm(Map.of("model", "qwen4:35b-a3b-bf16", "name", "small", "quantize", "q4_K_M")), ollama, page);
        await().atMost(Duration.ofSeconds(5)).until(() -> ollama.requests().size() == 2);

        ContainerSpec task = page.tasks().getFirst();
        assertThat(task.image()).isEqualTo("ghcr.io/ggml-org/llama.cpp:full-b9000");
        assertThat(task.entrypoint()).contains("Q4_K_M");
        assertThat(task.hostMounts()).extracting(mount -> mount.hostPath() + ":" + mount.target()).containsExactly("/srv/ollama:/root/.ollama/models");
    }

    @Test
    void reportsAFailedQuantizationWithLlamaCppsLastLines() {
        ollama.respond("POST /api/show", SHOWN_BF16);
        page.answerTasks(1, List.of("llama_model_quantize: failed to quantize: unknown model architecture: 'qwen4'"));

        act("variant", Map.of("model", "qwen4:35b-a3b-bf16", "name", "small", "quantize", "q8_0"));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            ((ServicePanel) rocm).renderPanel(config(rocm.defaultSettings()), withEmptyLists(), page);
            assertThat(page.variables().get("pulls")).asInstanceOf(InstanceOfAssertFactories.MAP)
                    .extractingByKey("create small").asString().contains("unknown model architecture: 'qwen4'").contains("failed=true");
        });
        assertThat(ollama.requests()).noneMatch(request -> request.startsWith("POST /api/create"));
    }

    @Test
    void refusesToQuantizeAModelWithoutALocalGgufFile() {
        ollama.respond("POST /api/show", "{\"modelfile\":\"FROM qwen4:35b\\n\"}");

        act("variant", Map.of("model", "qwen4:35b", "name", "small", "quantize", "q8_0"));

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            ((ServicePanel) rocm).renderPanel(config(rocm.defaultSettings()), withEmptyLists(), page);
            assertThat(page.variables().get("pulls")).asInstanceOf(InstanceOfAssertFactories.MAP)
                    .extractingByKey("create small").asString().contains("has no local GGUF file");
        });
        assertThat(page.tasks()).isEmpty();
    }

    @Test
    void createsVariantsWithAnotherPromptBatchSize() {
        ollama.respond("POST /api/create", "{\"status\":\"success\"}");

        assertThat(act("variant", Map.of("model", "qwen3:8b", "name", "qwen3:8b-batch", "batch-size", "1024")).success()).isTrue();
        await().atMost(Duration.ofSeconds(5)).until(() -> ollama.requests().size() == 1);

        assertThat(ollama.requests()).containsExactly(
                "POST /api/create {\"model\":\"qwen3:8b-batch\",\"from\":\"qwen3:8b\",\"stream\":true,\"parameters\":{\"num_batch\":1024}}");
    }

    @Test
    void refusesAnInvalidPromptBatchSize() {
        assertThat(act("variant", Map.of("model", "qwen3:8b", "name", "odd", "batch-size", "0")).success()).isFalse();
        assertThat(ollama.requests()).isEmpty();
    }

    @Test
    void marksAndUnmarksModelsToLoadOnStartup() {
        ActionResult marked = ((ServicePanel) rocm).act(config(rocm.defaultSettings().with("load-on-startup", "llama3")),
                "load-on-startup", actionForm(Map.of("model", "qwen3:8b", "enabled", "true")), ollama, page);
        ActionResult unmarked = ((ServicePanel) rocm).act(config(rocm.defaultSettings().with("load-on-startup", "llama3,qwen3:8b")),
                "load-on-startup", actionForm(Map.of("model", "qwen3:8b", "enabled", "false")), ollama, page);

        assertThat(marked.changedSettings()).isEqualTo(Map.of("load-on-startup", "llama3,qwen3:8b"));
        assertThat(unmarked.changedSettings()).isEqualTo(Map.of("load-on-startup", "llama3"));
        assertThat(ollama.requests()).isEmpty();
    }

    @Test
    void loadsTheModelsMarkedForStartupOnceTheServiceIsReady() {
        ollama.respond("POST /api/generate", "{\"done\":true}");

        ((ServiceListener) rocm).ready(config(rocm.defaultSettings().with("load-on-startup", "qwen3:8b,llama3")
                .with("keep-alive", "-1")), ollama);

        await().atMost(Duration.ofSeconds(5)).until(() -> ollama.requests().size() == 2);
        assertThat(ollama.requests()).containsExactlyInAnyOrder("POST /api/generate {\"model\":\"qwen3:8b\",\"keep_alive\":-1}",
                "POST /api/generate {\"model\":\"llama3\",\"keep_alive\":-1}");
    }

    @Test
    void showsWhichModelsLoadOnStartup() {
        ((ServicePanel) rocm).renderPanel(config(rocm.defaultSettings().with("load-on-startup", "qwen3:8b")), withEmptyLists(), page);

        assertThat(page.variables()).containsEntry("startupModels", List.of("qwen3:8b"));
    }

    @Test
    void sendsAKeepAliveInSecondsAsANumber() {
        ollama.respond("POST /api/generate", "{\"done\":true}");

        ActionResult loading = ((ServicePanel) rocm).act(config(rocm.defaultSettings().with("keep-alive", "-1")),
                "load", actionForm(Map.of("model", "qwen3:8b")), ollama, page);

        assertThat(loading.success()).isTrue();
        await().atMost(Duration.ofSeconds(5)).until(() -> ollama.requests().size() == 1);
        assertThat(ollama.requests()).containsExactly("POST /api/generate {\"model\":\"qwen3:8b\",\"keep_alive\":-1}");
    }

    @Test
    void refusesVariantsWithoutChangeOrWithAnUnknownOrSwitchedOffQuantization() {
        assertThat(act("variant", Map.of("model", "qwen3:8b", "name", "same")).success()).isFalse();
        assertThat(act("variant", Map.of("model", "qwen3:8b", "name", "odd", "quantize", "iq2_xxs")).success()).isFalse();
        ActionResult switchedOff = ((ServicePanel) rocm).act(config(rocm.defaultSettings().with("quantized-variants", "false")),
                "variant", actionForm(Map.of("model", "qwen3:8b", "name", "small", "quantize", "q4_K_M")), ollama, page);

        assertThat(switchedOff.success()).isFalse();
        assertThat(ollama.requests()).isEmpty();
    }

    @Test
    void pullsInTheBackgroundAndReportsErrors() {
        ollama.respond("POST /api/pull", "{\"status\":\"pulling\",\"total\":100,\"completed\":50}\n{\"error\":\"model not found\"}");

        assertThat(act("pull", Map.of("model", "nope:1b")).success()).isTrue();

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            ((ServicePanel) rocm).renderPanel(config(rocm.defaultSettings()), withEmptyLists(), page);
            assertThat(page.variables().get("pulls")).isEqualTo(Map.of("pull nope:1b", new JobProgress("error: model not found", 0, 0, true)));
            assertThat(page.variables().get("live")).isEqualTo(false);
        });
    }

    @Test
    void refusesToCancelAJobThatIsNotRunning() {
        assertThat(act("cancel", Map.of("job", "pull qwen3:8b")).success()).isFalse();
    }

    @Test
    void reportsWhatOllamaAnsweredWhenALoadIsRejected() {
        ollama.respond("POST /api/generate", 400, "{\"error\":\"model requires more system memory\"}");

        assertThat(act("load", Map.of("model", "qwen3:8b-128k")).success()).isTrue();

        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            ((ServicePanel) rocm).renderPanel(config(rocm.defaultSettings()), withEmptyLists(), page);
            assertThat(page.variables().get("pulls")).isEqualTo(
                    Map.of("load qwen3:8b-128k", new JobProgress("error: model requires more system memory", 0, 0, true)));
        });
    }

    @Test
    void reportsTheDownloadedShareOfAPull() {
        JobProgress progress = new JobProgress("pulling 1a2b", 805306368, 2147483648L, false);

        assertThat(progress.percent()).isEqualTo(37);
        assertThat(progress.size()).isEqualTo("0.8 / 2.0 GB");
        assertThat(new JobProgress("verifying sha256 digest").hasSize()).isFalse();
    }

    @Test
    void rejectsInvalidModelNamesAndUnknownActions() {
        assertThat(act("delete", Map.of("model", "../etc")).success()).isFalse();
        assertThat(act("format-disk", Map.of("model", "qwen3:8b")).success()).isFalse();
        assertThat(ollama.requests()).isEmpty();
    }

    private ActionResult act(String action, Map<String, String> fields) {
        return ((ServicePanel) rocm).act(config(rocm.defaultSettings()), action, actionForm(fields), ollama, page);
    }

    private FormData actionForm(Map<String, String> fields) {
        Map<String, List<String>> form = new LinkedHashMap<>();
        fields.forEach((key, value) -> form.put(key, List.of(value)));
        return new FormData(form);
    }

    private FakeOllama withEmptyLists() {
        ollama.respond("GET /api/tags", "{\"models\":[]}");
        ollama.respond("GET /api/ps", "{\"models\":[]}");
        return ollama;
    }

    private ManagedLlmServiceType type(String id) {
        return types.stream().filter(type -> type.id().value().equals(id)).map(ManagedLlmServiceType.class::cast)
                .findFirst().orElseThrow();
    }

    @Test
    void runsThePickedImageVersion() {
        Settings picked = ((ImageVersioning) rocm).withImage(rocm.defaultSettings(), "ollama/ollama:0.41.0-rocm");

        assertThat(rocm.containerSpec(config(picked)).image()).isEqualTo("ollama/ollama:0.41.0-rocm");
    }

    private LlmServiceConfig config(Settings settings, LlmDevice... devices) {
        return new LlmServiceConfig("s1", "Ollama", settings, List.of(devices));
    }

    private FormData form(Map<String, String> overrides) {
        Map<String, String> fields = new LinkedHashMap<>(rocm.defaultSettings().values());
        fields.remove("flash-attention");
        fields.putAll(overrides);
        Map<String, List<String>> form = new LinkedHashMap<>();
        fields.forEach((key, value) -> form.put(key, List.of(value)));
        return new FormData(form);
    }

}
