package com.linkintersystems.myai.plugins.strata;

import com.linkintersystems.myai.plugin.api.ActionResult;
import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.BearerAuthenticated;
import com.linkintersystems.myai.plugin.api.CommandSite;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.ContainerVolume;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.HostMount;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
import com.linkintersystems.myai.plugin.api.InstalledModel;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.ModelManagement;
import com.linkintersystems.myai.plugin.api.ModelProgress;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.ServicePanel;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import com.linkintersystems.myai.plugin.api.WebInterfaces;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

final class StrataServiceType implements ManagedLlmServiceType, ImageVersioning, SettingsPage<LlmServiceConfig>, ServicePanel,
        BearerAuthenticated, WebInterfaces, ModelManagement {

    private static final int API_PORT = 8080;
    private static final String DEFAULT_IMAGE = "ghcr.io/niko1221/strata:0.2.2-rocm-gfx120x";
    private static final long SHM_SIZE = 2L * 1024 * 1024 * 1024;

    @Override
    public TypeId id() {
        return new TypeId("strata");
    }

    @Override
    public String displayName() {
        return "Strata";
    }

    @Override
    public Settings defaultSettings() {
        byte[] key = new byte[24];
        new SecureRandom().nextBytes(key);
        return new Settings(Map.of(StrataSettings.IMAGE, DEFAULT_IMAGE, StrataSettings.MODEL, "qwen/IQ3_S",
                StrataSettings.CONTEXT, "65536", StrataSettings.PARALLEL, "0", StrataSettings.KV, StrataSettings.DEFAULT_KV),
                Map.of(StrataSettings.API_KEY, new Secret(HexFormat.of().formatHex(key))));
    }

    @Override
    public SettingsPage<LlmServiceConfig> settingsPage() {
        return this;
    }

    @Override
    public Html render(LlmServiceConfig subject, PageContext context) {
        return settingsPage(new StrataSettings(subject.settings()), subject, List.of(), context);
    }

    @Override
    public SubmitResult submit(LlmServiceConfig subject, FormData form, PageContext context) {
        StrataSettings.Validated validated = new StrataSettings(subject.settings()).parse(form, subject.devices());
        if (!validated.isValid()) {
            return new SubmitResult.Invalid(
                    settingsPage(new StrataSettings(validated.settings()), subject, validated.errors(), context));
        }
        return new SubmitResult.Saved(validated.settings());
    }

    @Override
    public ContainerSpec containerSpec(LlmServiceConfig config) {
        StrataSettings settings = new StrataSettings(config.settings());
        StrataModel model = settings.model();
        ContainerSpec.Builder spec = new ContainerSpec.Builder(settings.value(StrataSettings.IMAGE), API_PORT)
                .command(List.of("run"))
                .environment("MODEL", model.size())
                .environment("CONTEXT", settings.value(StrataSettings.CONTEXT))
                .environment("PARALLEL", String.valueOf(settings.requestsAtOnce()))
                .environment("GPU_ROLES", settings.gpuRoles(config.devices()))
                .environment("KV", settings.kv())
                .environment("PRESET", settings.preset(config.devices()))
                .shmSizeBytes(SHM_SIZE)
                .unlimitedMemlock()
                .stopTimeout(Duration.ofMinutes(2));
        model.family().ifPresent(family -> spec.environment("FAMILY", family));
        String engineSettings = settings.engineSettings(config.devices());
        if (!engineSettings.isEmpty()) {
            spec.environment("STRATA_SET", engineSettings);
        }
        settings.apiKey().ifPresent(key -> spec.environment("API_KEY", key.reveal()));
        settings.dataPath().ifPresentOrElse(
                path -> spec.hostMount(new HostMount(path, "/data", false)),
                () -> spec.volume(new ContainerVolume("data", "/data", false)));
        List<GpuRole> roles = settings.roles(config.devices());
        if (!roles.isEmpty()) {
            spec.deviceNode("/dev/kfd");
        }
        roles.forEach(role -> role.gpu().deviceNodes().stream().filter(node -> node.contains("/renderD")).forEach(spec::deviceNode));
        return spec.build();
    }

    @Override
    public Settings withImage(Settings settings, String image) {
        return settings.with(StrataSettings.IMAGE, Objects.requireNonNull(image, "image"));
    }

    @Override
    public Optional<String> bearerToken(LlmServiceConfig config) {
        return new StrataSettings(config.settings()).apiKey().map(Secret::reveal);
    }

    @Override
    public List<WebInterfaceDefinition> webInterfaces() {
        return List.of(new WebInterfaceDefinition("web", "Web UI", "/", false));
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        return new StrataApi(connection).models();
    }

    @Override
    public Html renderPanel(LlmServiceConfig config, ServiceConnection connection, PageContext context) {
        return context.render("panel", telemetryVariables(config, connection));
    }

    @Override
    public Optional<Html> renderSummary(LlmServiceConfig config, ServiceConnection connection, PageContext context) {
        Map<String, Object> variables = telemetryVariables(config, connection);
        variables.put("expertCache", new StrataApi(connection).expertCache().orElse(null));
        return Optional.of(context.render("summary", variables));
    }

    private Map<String, Object> telemetryVariables(LlmServiceConfig config, ServiceConnection connection) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("telemetry", new StrataApi(connection).telemetry().orElse(null));
        variables.put("model", new StrataSettings(config.settings()).modelLabel());
        return variables;
    }

    @Override
    public ActionResult act(LlmServiceConfig config, String action, FormData form, ServiceConnection connection,
            PageContext context) {
        return new ActionResult(false, "Strata has no action " + action);
    }

    private Html settingsPage(StrataSettings settings, LlmServiceConfig subject, List<String> errors, PageContext context) {
        Map<String, Object> variables = new HashMap<>(Map.of(
                "image", settings.value(StrataSettings.IMAGE),
                "model", settings.value(StrataSettings.MODEL),
                "context", settings.value(StrataSettings.CONTEXT),
                "parallel", settings.value(StrataSettings.PARALLEL),
                "dataPath", settings.value(StrataSettings.DATA_PATH),
                "apiKeySet", settings.apiKey().isPresent(),
                "modelSuggestions", new StrataCatalog().keys(),
                "gpuRoles", settings.roles(subject.devices()),
                "roles", StrataSettings.ROLES,
                "errors", errors));
        variables.put("contextLengths", StrataSettings.CONTEXT_LENGTHS);
        variables.put("kv", settings.kv());
        variables.put("kvFormats", StrataSettings.KV_FORMATS);
        variables.put("promptCache", settings.value(StrataSettings.PROMPT_CACHE.key()));
        variables.put("promptCacheEvery", settings.value(StrataSettings.PROMPT_CACHE_EVERY.key()));
        variables.put("prefill", settings.value(StrataSettings.PREFILL.key()));
        variables.put("conversationCache", settings.value(StrataSettings.CONVERSATION_CACHE.key()));
        variables.put("conversationCacheSlots", settings.value(StrataSettings.CONVERSATION_CACHE_SLOTS.key()));
        variables.put("conversationCacheMinFree", settings.value(StrataSettings.CONVERSATION_CACHE_MIN_FREE.key()));
        variables.put("conversationCacheMinTokens", settings.value(StrataSettings.CONVERSATION_CACHE_MIN_TOKENS.key()));
        variables.put("conversationCacheParkGain", settings.value(StrataSettings.CONVERSATION_CACHE_PARK_GAIN.key()));
        variables.put("conversationCacheRewindKeep", settings.value(StrataSettings.CONVERSATION_CACHE_REWIND_KEEP.key()));
        variables.put("conversationCacheSwapBlock", settings.value(StrataSettings.CONVERSATION_CACHE_SWAP_BLOCK.key()));
        variables.put("prefillPipe", settings.value(StrataSettings.PREFILL_PIPE.key()));
        variables.put("expertCache", settings.value(StrataSettings.EXPERT_CACHE.key()));
        variables.put("layerSplit", settings.value(StrataSettings.LAYER_SPLIT.key()));
        variables.put("passed", settings.passedEngineOptions());
        variables.put("pipelineWindows", settings.value(StrataSettings.PIPELINE_WINDOWS.key()));
        variables.put("residentBudget", settings.value(StrataSettings.RESIDENT_BUDGET.key()));
        variables.put("prefillCpuShare", settings.value(StrataSettings.PREFILL_CPU_SHARE.key()));
        variables.put("hcQ8", settings.value(StrataSettings.HC_Q8.key()));
        variables.put("kva", settings.value(StrataSettings.KVA.key()));
        variables.put("routePrior", settings.value(StrataSettings.ROUTE_PRIOR.key()));
        variables.put("routeTailSkip", settings.value(StrataSettings.ROUTE_TAIL_SKIP.key()));
        variables.put("spec", settings.value(StrataSettings.SPEC.key()));
        variables.put("undeclaredToolCalls", settings.value(StrataSettings.UNDECLARED_TOOL_CALLS.key()));
        variables.put("specMinP", settings.value(StrataSettings.SPEC_MIN_P.key()));
        return context.render("settings", variables);
    }

    @Override
    public String storagePath() {
        return StrataModelStorage.PATH;
    }

    @Override
    public List<String> listCommand(LlmServiceConfig config, CommandSite site) {
        return storage().listCommand();
    }

    @Override
    public List<InstalledModel> installedModels(String listOutput) {
        return storage().installedModels(listOutput);
    }

    @Override
    public List<String> installCommand(LlmServiceConfig config, CommandSite site, String model) {
        return storage().installCommand(new StrataModel(model));
    }

    @Override
    public Optional<ModelProgress> installProgress(String line) {
        return new StrataInstallProgress().of(line);
    }

    @Override
    public List<String> removeCommand(LlmServiceConfig config, CommandSite site, String model) {
        return storage().removeCommand(model);
    }

    @Override
    public Optional<String> invalidModelName(String model) {
        return StrataModel.FORMAT.matcher(model).matches() ? Optional.empty()
                : Optional.of("A Strata model is family/size as Strata names them, e.g. qwen/IQ3_S");
    }

    @Override
    public List<String> suggestedModels(LlmServiceConfig config) {
        return new StrataCatalog().keys();
    }

    @Override
    public Optional<String> selectedModel(LlmServiceConfig config) {
        return Optional.of(new StrataSettings(config.settings()).value(StrataSettings.MODEL));
    }

    private StrataModelStorage storage() {
        return new StrataModelStorage(new StrataModelNames(new StrataCatalog()));
    }

    @Override
    public Set<ApiFlavor> apis() {
        return Set.of(ApiFlavor.OPENAI);
    }
}
