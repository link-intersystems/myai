package com.linkintersystems.myai.plugins.strata;

import static java.util.Map.entry;
import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.BearerAuthenticated;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
import com.linkintersystems.myai.plugin.api.LlmDevice;
import com.linkintersystems.myai.plugin.api.LlmDeviceKind;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.ServicePanel;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;

class StrataPluginComponentTest {

    private static final LlmDevice GPU0 = new LlmDevice("0000:03:00.0", LlmDeviceKind.DISCRETE_GPU, "R9700",
            List.of("/dev/dri/card1", "/dev/dri/renderD128"), false);
    private static final LlmDevice GPU1 = new LlmDevice("0000:07:00.0", LlmDeviceKind.DISCRETE_GPU, "R9700",
            List.of("/dev/dri/card2", "/dev/dri/renderD129"), false);
    private static final LlmDevice CPU = new LlmDevice("cpu", LlmDeviceKind.CPU, "CPU", List.of(), false);

    private final ManagedLlmServiceType strata = (ManagedLlmServiceType) new StrataPlugin().llmServiceTypes().getFirst();
    private final Settings settings = strata.defaultSettings().withSecret("api-key", new Secret("k3y"));
    private final FakeStrata service = new FakeStrata();
    private final RecordingPageContext page = new RecordingPageContext();

    @Test
    void generatesADifferentApiKeyForEveryNewService() {
        String first = strata.defaultSettings().secret("api-key").orElseThrow().reveal();
        String second = strata.defaultSettings().secret("api-key").orElseThrow().reveal();

        assertThat(first).hasSize(48).isNotEqualTo(second);
    }

    @Test
    void runsTheChosenCatalogModelWithItsSettingsAsStrataEnvironment() {
        Settings configured = settings.with("model", "swift/IQ2_XS").with("context", "327680").with("parallel", "2")
                .with("role-0000:03:00.0", "helper").with("role-0000:07:00.0", "main");

        ContainerSpec spec = strata.containerSpec(config(configured, GPU1, CPU, GPU0));

        assertThat(spec.environment()).containsEntry("FAMILY", "swift").containsEntry("MODEL", "IQ2_XS")
                .containsEntry("CONTEXT", "327680").containsEntry("PARALLEL", "3")
                .containsEntry("GPU_ROLES", "0=helper,1=main").containsEntry("API_KEY", "k3y");
        assertThat(spec.deviceNodes()).containsExactly("/dev/kfd", "/dev/dri/renderD128", "/dev/dri/renderD129");
        assertThat(spec.command()).containsExactly("run");
        assertThat(spec.apiPort()).isEqualTo(8080);
        assertThat(spec.shmSizeBytes()).isEqualTo(2L * 1024 * 1024 * 1024);
        assertThat(spec.unlimitedMemlock()).isTrue();
        assertThat(spec.stopTimeout()).isEqualTo(Duration.ofMinutes(2));
        assertThat(spec.volumes()).singleElement().satisfies(volume -> assertThat(volume.target()).isEqualTo("/data"));
    }

    @Test
    void makesTheFirstGpuMainByDefault() {
        assertThat(strata.containerSpec(config(settings, GPU0, GPU1)).environment()).containsEntry("GPU_ROLES", "0=main,1=helper");
    }

    @Test
    void leavesEngineTuningToStrataByDefault() {
        assertThat(strata.containerSpec(config(settings, GPU0, GPU1)).environment()).containsEntry("KV", "int8")
                .doesNotContainKey("STRATA_SET");
    }

    @Test
    void usesAnotherPresetForAnotherModelSoStrataKeepsTheirLaunchesApart() {
        String qwen = strata.containerSpec(config(settings, GPU0)).environment().get("PRESET");
        String nemochonk = strata.containerSpec(config(settings.with("model", "nemochonk/Ultra"), GPU0)).environment().get("PRESET");

        assertThat(nemochonk).matches("myai-[0-9a-f]{8}").isNotEqualTo(qwen);
    }

    @Test
    void usesAnotherPresetForOtherTuningSoClearedValuesDoNotLinger() {
        String untuned = strata.containerSpec(config(settings, GPU0)).environment().get("PRESET");
        String tuned = strata.containerSpec(config(settings.with("prefill", "4096"), GPU0)).environment().get("PRESET");

        assertThat(untuned).matches("myai-[0-9a-f]{8}").isNotEqualTo(tuned);
        assertThat(strata.containerSpec(config(settings.with("prefill", ""), GPU0)).environment().get("PRESET")).isEqualTo(untuned);
    }

    @Test
    void passesSavedEngineTuningToStrata() {
        SubmitResult result = strata.settingsPage().submit(config(settings, GPU0, GPU1), form(passed(Map.ofEntries(entry("kv", "q4_0"),
                entry("prompt-cache", "6"), entry("prompt-cache-every", "8192"), entry("conversation-cache-mib", "4096"),
                entry("conversation-cache-slots", "4"),
                entry("conversation-cache-min-free-mib", "2560"), entry("conversation-cache-min-tokens", "1024"),
                entry("conversation-cache-park-gain", "512"), entry("conversation-cache-rewind-keep", "64"),
                entry("conversation-cache-swap-block-mib", "256"),
                entry("prefill", "auto:16384"), entry("prefill-pipe", "1"), entry("expert-cache", "auto"), entry("resident-budget-gib", "47"), entry("layer-split", "24"),
                entry("pipeline-windows", "2"), entry("spec", "4"), entry("spec-min-p", "0.5"),
                entry("STRATA_PREFILL_CPU_SHARE", "0"), entry("STRATA_HC_Q8", "1"), entry("STRATA_KVA", "0"),
                entry("STRATA_ROUTE_PRIOR", "0"), entry("STRATA_ROUTE_TAIL_SKIP", "0"),
                entry("STRATA_UNDECLARED_TOOL_CALLS", "call")))), page);

        assertThat(result).isInstanceOfSatisfying(SubmitResult.Saved.class, saved -> assertThat(
                strata.containerSpec(config(saved.settings(), GPU0, GPU1)).environment()).containsEntry("KV", "q4_0")
                .containsEntry("STRATA_SET",
                        "prompt-cache=6 prompt-cache-every=8192 conversation-cache-mib=4096 conversation-cache-slots=4"
                                + " conversation-cache-min-free-mib=2560 conversation-cache-min-tokens=1024 conversation-cache-park-gain=512"
                                + " conversation-cache-rewind-keep=64 conversation-cache-swap-block-mib=256 prefill=auto:16384 prefill-pipe=1 expert-cache=auto resident-budget-gib=47 layer-split=24"
                                + " pipeline-windows=2 spec=4 spec-min-p=0.5 STRATA_PREFILL_CPU_SHARE=0 STRATA_HC_Q8=1 STRATA_KVA=0"
                                + " STRATA_ROUTE_PRIOR=0 STRATA_ROUTE_TAIL_SKIP=0 STRATA_UNDECLARED_TOOL_CALLS=call"));
    }

    @Test
    void passesTuningSavedBeforeItCouldBeDisabled() {
        assertThat(strata.containerSpec(config(settings.with("prefill", "4096"), GPU0)).environment())
                .containsEntry("STRATA_SET", "prefill=4096");
    }

    @Test
    void keepsButDoesNotPassTuningThatIsNotChecked() {
        SubmitResult result = strata.settingsPage().submit(config(settings, GPU0),
                form(Map.of("prefill", "4096", "spec", "4", "spec-enabled", "true")), page);

        assertThat(result).isInstanceOfSatisfying(SubmitResult.Saved.class, saved -> {
            assertThat(saved.settings().get("prefill")).contains("4096");
            assertThat(strata.containerSpec(config(saved.settings(), GPU0)).environment()).containsEntry("STRATA_SET", "spec=4");
        });
    }

    @Test
    void acceptsALayerSplitThatDoesNotFitWhenItIsNotPassed() {
        SubmitResult result = strata.settingsPage().submit(config(settings, GPU0, GPU1), form(Map.of("layer-split", "24,36")), page);

        assertThat(result).isInstanceOf(SubmitResult.Saved.class);
    }

    @Test
    void dropsALayerSplitThatNoLongerFitsTheAssignedGpus() {
        Settings split = settings.with("layer-split", "24");

        assertThat(strata.containerSpec(config(split, GPU0)).environment()).doesNotContainKey("STRATA_SET");
    }

    @Test
    void refusesInvalidEngineTuning() {
        assertThat(errors(config(settings, GPU0), Map.of("prefill", "fast")))
                .isEqualTo(List.of("Prefill must be empty, auto, auto:<tokens> or a number of tokens"));
        assertThat(errors(config(settings, GPU0), Map.of("prompt-cache-every", "0")))
                .isEqualTo(List.of("Prompt cache every must be empty or a positive number of tokens"));
        assertThat(errors(config(settings, GPU0), Map.of("spec", "0")))
                .isEqualTo(List.of("Spec must be empty or 1 to 99 tokens"));
        assertThat(errors(config(settings, GPU0), Map.of("spec-min-p", "1.5")))
                .isEqualTo(List.of("Spec min p must be empty or a number from 0 to 1"));
        assertThat(errors(config(settings, GPU0), Map.of("conversation-cache-mib", "-1")))
                .isEqualTo(List.of("Conversation cache must be empty or 0 to 9999999 MiB"));
        assertThat(errors(config(settings, GPU0), Map.of("conversation-cache-slots", "1000")))
                .isEqualTo(List.of("Conversation cache slots must be empty or 0 to 999"));
        assertThat(errors(config(settings, GPU0), Map.of("conversation-cache-min-free-mib", "-1")))
                .isEqualTo(List.of("Conversation cache min free must be empty or 0 to 9999999 MiB"));
        assertThat(errors(config(settings, GPU0), Map.of("conversation-cache-min-tokens", "x")))
                .isEqualTo(List.of("Conversation cache min tokens must be empty or 0 to 9999999 tokens"));
        assertThat(errors(config(settings, GPU0), Map.of("conversation-cache-park-gain", "10000000")))
                .isEqualTo(List.of("Conversation cache park gain must be empty or 0 to 9999999 tokens"));
        assertThat(errors(config(settings, GPU0), Map.of("conversation-cache-rewind-keep", "1.5")))
                .isEqualTo(List.of("Conversation cache rewind keep must be empty or 0 to 9999999 tokens"));
        assertThat(errors(config(settings, GPU0), Map.of("conversation-cache-swap-block-mib", "257")))
                .isEqualTo(List.of("Conversation cache swap block must be empty or 0 to 256 MiB"));
        assertThat(errors(config(settings, GPU0), Map.of("resident-budget-gib", "0")))
                .isEqualTo(List.of("Resident budget must be empty or 1 to 9999 GiB"));
        assertThat(errors(config(settings, GPU0), Map.of("STRATA_PREFILL_CPU_SHARE", "1.5")))
                .isEqualTo(List.of("CPU prefill share must be empty, auto or a number from 0 to 1"));
        assertThat(errors(config(settings, GPU0), Map.of("STRATA_HC_Q8", "2")))
                .isEqualTo(List.of("HC Q8 must be empty, 0 or 1"));
        assertThat(errors(config(settings, GPU0), Map.of("STRATA_KVA", "yes")))
                .isEqualTo(List.of("KVA must be empty, 0 or 1"));
        assertThat(errors(config(settings, GPU0), Map.of("STRATA_ROUTE_PRIOR", "-1")))
                .isEqualTo(List.of("Route prior must be empty or a number from 0 to 99.999"));
        assertThat(errors(config(settings, GPU0), Map.of("STRATA_ROUTE_TAIL_SKIP", "10")))
                .isEqualTo(List.of("Route tail skip must be empty or a rank from 0 to 9"));
        assertThat(errors(config(settings, GPU0), Map.of("STRATA_UNDECLARED_TOOL_CALLS", "reject")))
                .isEqualTo(List.of("Undeclared tool calls must be empty, text or call"));
        assertThat(errors(config(settings, GPU0), Map.of("pipeline-windows", "3")))
                .isEqualTo(List.of("Pipeline windows must be empty, 0, 1 or 2"));
        assertThat(errors(config(settings, GPU0), Map.of("kv", "q2")))
                .isEqualTo(List.of("Unknown KV format"));
        assertThat(errors(config(settings, GPU0, GPU1), Map.of("layer-split", "24,36", "layer-split-enabled", "true")))
                .isEqualTo(List.of("Layer split needs one rising first layer for each GPU after the first"));
    }

    @Test
    void keepsItsDataInTheConfiguredHostPath() {
        ContainerSpec spec = strata.containerSpec(config(settings.with("data-path", "/ai/strata"), GPU0));

        assertThat(spec.volumes()).isEmpty();
        assertThat(spec.hostMounts()).singleElement().satisfies(mount -> assertThat(mount.hostPath()).isEqualTo("/ai/strata"));
    }

    @Test
    void savesSettingsAndKeepsTheStoredApiKeyWhenTheFieldIsEmpty() {
        LlmServiceConfig config = config(settings.withSecret("api-key", Secret.REDACTED), GPU0);

        SubmitResult result = strata.settingsPage().submit(config, form(Map.of("context", "131072", "role-0000:03:00.0", "main")), page);

        assertThat(result).isInstanceOfSatisfying(SubmitResult.Saved.class, saved -> {
            assertThat(saved.settings().get("context")).contains("131072");
            assertThat(saved.settings().secret("api-key")).contains(Secret.REDACTED);
        });
        SubmitResult replaced = strata.settingsPage().submit(config, form(Map.of("api-key", "n3w")), page);
        assertThat(replaced).isInstanceOfSatisfying(SubmitResult.Saved.class,
                saved -> assertThat(saved.settings().secret("api-key")).contains(new Secret("n3w")));
    }

    @Test
    void keepsTheDefaultRolesOfGpusAssignedInTheSameSave() {
        SubmitResult result = strata.settingsPage().submit(config(settings, GPU0, GPU1), form(Map.of()), page);

        assertThat(result).isInstanceOfSatisfying(SubmitResult.Saved.class, saved -> assertThat(
                strata.containerSpec(config(saved.settings(), GPU0, GPU1)).environment()).containsEntry("GPU_ROLES", "0=main,1=helper"));
    }

    @Test
    void needsAGpuAMainRoleAndAModelName() {
        assertThat(errors(config(settings, CPU), Map.of())).isEqualTo(List.of("Strata needs at least one assigned GPU"));
        assertThat(errors(config(settings, GPU0), Map.of("role-0000:03:00.0", "helper"))).isEqualTo(List.of("One GPU must have the role main"));
        assertThat(errors(config(settings, GPU0), Map.of("model", "qwen/IQ3 S"))).isEqualTo(List.of("Model must be a size or family/size, e.g. qwen/IQ3_S"));
        assertThat(errors(config(settings, GPU0), Map.of("model", ""))).isEqualTo(List.of("Model must be a size or family/size, e.g. qwen/IQ3_S"));
    }

    @Test
    void runsAModelOutsideItsCatalogForNewerStrataImages() {
        SubmitResult result = strata.settingsPage().submit(config(settings, GPU0), form(Map.of("model", "hy4-flash/SQ-64")), page);

        assertThat(result).isInstanceOfSatisfying(SubmitResult.Saved.class, saved -> assertThat(
                strata.containerSpec(config(saved.settings(), GPU0)).environment())
                .containsEntry("FAMILY", "hy4-flash").containsEntry("MODEL", "SQ-64"));
    }

    @Test
    void leavesTheFamilyToStrataForAModelSizeAlone() {
        ContainerSpec spec = strata.containerSpec(config(settings.with("model", "IQ3_XXS"), GPU0));

        assertThat(spec.environment()).containsEntry("MODEL", "IQ3_XXS").doesNotContainKey("FAMILY");
    }

    @Test
    void suggestsTheCatalogModelsOnItsSettingsPage() {
        strata.settingsPage().render(config(settings, GPU0), page);

        assertThat(page.variables().get("modelSuggestions")).asInstanceOf(InstanceOfAssertFactories.list(String.class))
                .startsWith("qwen/IQ3_S").contains("qwen4-35b-a3b/Balanced", "inkling-2-mini/SQ-15", "hy4-flash/SQ-64");
    }

    @Test
    void suggestsContextLengthsOnItsSettingsPage() {
        strata.settingsPage().render(config(settings, GPU0), page);

        assertThat(page.variables()).containsEntry("contextLengths",
                List.of("32768", "65536", "98304", "131072", "163840", "196608", "229376", "262144",
                        "327680", "393216", "458752", "524288"));
    }

    @Test
    void authenticatesWithItsApiKey() {
        assertThat(((BearerAuthenticated) strata).bearerToken(config(settings))).contains("k3y");
    }

    @Test
    void listsTheModelItServesAndShowsItsTelemetry() {
        service.respond("GET /v1/models", "{\"data\":[{\"id\":\"qwen3.8-flash-next\"}]}");
        service.respond("GET /v1/telemetry", "{\"instance\":{\"state\":\"ready\"},\"model\":{\"id\":\"qwen3.8-flash-next\",\"context\":327680},"
                + "\"work\":{\"active\":1,\"slots_effective\":3,\"queued\":0},\"recent\":[{\"decode_ms\":2000,\"output_tokens\":100}],"
                + "\"ram\":{\"used\":1,\"total\":2},\"totals\":{\"requests\":7,\"output_tokens\":900},"
                + "\"devices\":[{\"name\":\"R9700\",\"mem_used\":30,\"mem_total\":32,\"util\":97,\"temp\":71.5,\"power\":280}]}");

        assertThat(strata.availableModels(config(settings, GPU0), service)).containsExactly("qwen3.8-flash-next");
        ((ServicePanel) strata).renderPanel(config(settings, GPU0), service, page);

        assertThat(page.variables().get("telemetry")).isInstanceOfSatisfying(Telemetry.class, telemetry -> {
            assertThat(telemetry.state()).isEqualTo("ready");
            assertThat(telemetry.lastSpeed()).isEqualTo("50.0 tok/s");
            assertThat(telemetry.devices()).singleElement().satisfies(device -> assertThat(device.utilization()).isEqualTo(97));
        });
    }

    @Test
    void summarizesItsTelemetryOnTheDashboard() {
        service.respond("GET /v1/telemetry", "{\"instance\":{\"state\":\"ready\"},\"model\":{\"id\":\"qwen3.8-flash-next\",\"context\":327680},"
                + "\"work\":{\"active\":1,\"slots_effective\":3,\"queued\":0},\"recent\":[],\"ram\":{\"used\":1,\"total\":2},"
                + "\"totals\":{\"requests\":7,\"output_tokens\":900},\"devices\":[]}");

        assertThat(((ServicePanel) strata).renderSummary(config(settings, GPU0), service, page)).map(Html::value).contains("summary");
        assertThat(page.variables().get("telemetry")).isInstanceOfSatisfying(Telemetry.class,
                telemetry -> assertThat(telemetry.state()).isEqualTo("ready"));
        assertThat(page.variables().get("expertCache")).isNull();
    }

    @Test
    void summarizesTheActiveRequestsWithTheirContextFill() {
        service.respond("GET /v1/telemetry", "{\"instance\":{\"state\":\"ready\"},\"model\":{\"id\":\"qwen\",\"context\":65536},"
                + "\"work\":{\"slots\":[{\"slot\":0,\"state\":\"decoding\",\"held_tokens\":16384},{\"slot\":1,\"state\":\"idle\",\"held_tokens\":0}],"
                + "\"requests\":[{\"id\":\"3f2a9c1e77\",\"state\":\"decoding\",\"slot\":0,\"prompt_tokens\":16000},"
                + "{\"id\":\"b71\",\"state\":\"queued\",\"slot\":null,\"prompt_tokens\":1200}]}}");

        ((ServicePanel) strata).renderSummary(config(settings, GPU0), service, page);

        assertThat(page.variables().get("telemetry")).isInstanceOfSatisfying(Telemetry.class,
                telemetry -> assertThat(telemetry.activeRequests()).extracting(ActiveRequest::text).containsExactly(
                        "Request 3f2a9c1e decoding · context 16384 / 65536 (25 %)",
                        "Request b71 queued · prompt 1200 tokens"));
    }

    @Test
    void summarizesTheExpertsInVram() {
        service.respond("GET /metrics", "{\"engine\":{\"expert_slots\":3872,\"experts\":24576}}");

        ((ServicePanel) strata).renderSummary(config(settings, GPU0), service, page);

        assertThat(page.variables().get("expertCache")).isInstanceOfSatisfying(ExpertCache.class,
                experts -> assertThat(experts.text()).isEqualTo("Experts in VRAM 3872 / 24576"));
    }

    @Test
    void summarizesTheExpertsInVramWithoutAKnownTotal() {
        service.respond("GET /metrics", "{\"engine\":{\"expert_slots\":3872}}");

        ((ServicePanel) strata).renderSummary(config(settings, GPU0), service, page);

        assertThat(page.variables().get("expertCache")).isInstanceOfSatisfying(ExpertCache.class,
                experts -> assertThat(experts.text()).isEqualTo("Experts in VRAM 3872"));
    }

    @Test
    void showsNoTelemetryWhenStrataDoesNotReportIt() {
        ((ServicePanel) strata).renderPanel(config(settings, GPU0), service, page);

        assertThat(page.variables().get("telemetry")).isNull();
    }

    private Object errors(LlmServiceConfig config, Map<String, String> fields) {
        assertThat(strata.settingsPage().submit(config, form(fields), page)).isInstanceOf(SubmitResult.Invalid.class);
        return page.variables().get("errors");
    }

    @Test
    void runsThePickedImageVersion() {
        Settings picked = ((ImageVersioning) strata).withImage(settings, "ghcr.io/niko1221/strata:0.3.0-rocm-gfx120x");

        assertThat(strata.containerSpec(config(picked)).image()).isEqualTo("ghcr.io/niko1221/strata:0.3.0-rocm-gfx120x");
    }

    private LlmServiceConfig config(Settings settings, LlmDevice... devices) {
        return new LlmServiceConfig("s1", "Strata", settings, List.of(devices));
    }

    private Map<String, String> passed(Map<String, String> tuning) {
        Map<String, String> fields = new LinkedHashMap<>(tuning);
        tuning.keySet().forEach(key -> fields.put(key + "-enabled", "true"));
        return fields;
    }

    private FormData form(Map<String, String> overrides) {
        Map<String, String> fields = new LinkedHashMap<>(strata.defaultSettings().values());
        fields.putAll(overrides);
        Map<String, List<String>> form = new LinkedHashMap<>();
        fields.forEach((key, value) -> form.put(key, List.of(value)));
        return new FormData(form);
    }
}
