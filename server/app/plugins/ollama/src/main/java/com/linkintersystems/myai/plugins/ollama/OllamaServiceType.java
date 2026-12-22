package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.ActionResult;
import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.CommandSite;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
import com.linkintersystems.myai.plugin.api.InstalledModel;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.ModelManagement;
import com.linkintersystems.myai.plugin.api.ModelProgress;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.ServiceListener;
import com.linkintersystems.myai.plugin.api.ServicePanel;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

final class OllamaServiceType implements ManagedLlmServiceType, ImageVersioning, SettingsPage<LlmServiceConfig>, ServicePanel,
        ServiceListener, ModelManagement {

    private static final int API_PORT = 11434;

    private final OllamaBackend backend;
    private final OllamaJobs jobs;

    OllamaServiceType(OllamaBackend backend, OllamaJobs jobs) {
        this.backend = Objects.requireNonNull(backend, "backend");
        this.jobs = Objects.requireNonNull(jobs, "jobs");
    }

    @Override
    public TypeId id() {
        return backend.typeId();
    }

    @Override
    public String displayName() {
        return backend.displayName();
    }

    @Override
    public Settings defaultSettings() {
        return backend.defaultSettings();
    }

    @Override
    public SettingsPage<LlmServiceConfig> settingsPage() {
        return this;
    }

    @Override
    public Html render(LlmServiceConfig subject, PageContext context) {
        return settingsPage(new OllamaSettings(subject.settings()), List.of(), context);
    }

    @Override
    public SubmitResult submit(LlmServiceConfig subject, FormData form, PageContext context) {
        OllamaSettings.Validated validated = new OllamaSettings(subject.settings()).parse(form);
        if (!validated.isValid()) {
            return new SubmitResult.Invalid(settingsPage(new OllamaSettings(validated.settings()), validated.errors(), context));
        }
        return new SubmitResult.Saved(validated.settings());
    }

    @Override
    public ContainerSpec containerSpec(LlmServiceConfig config) {
        OllamaSettings settings = new OllamaSettings(config.settings());
        ContainerSpec.Builder spec = new ContainerSpec.Builder(settings.image(), API_PORT)
                .environment("OLLAMA_HOST", "0.0.0.0:" + API_PORT)
                .environment("OLLAMA_CONTEXT_LENGTH", settings.value(OllamaSettings.CONTEXT_LENGTH))
                .environment("OLLAMA_NUM_PARALLEL", settings.value(OllamaSettings.PARALLEL))
                .environment("OLLAMA_MAX_LOADED_MODELS", settings.value(OllamaSettings.MAX_LOADED_MODELS))
                .environment("OLLAMA_KEEP_ALIVE", settings.value(OllamaSettings.KEEP_ALIVE))
                .environment("OLLAMA_FLASH_ATTENTION", settings.flashAttention() ? "1" : "0")
                .environment("OLLAMA_KV_CACHE_TYPE", settings.value(OllamaSettings.KV_CACHE_TYPE))
                .environment("OLLAMA_LOAD_TIMEOUT", "15m")
                .stopTimeout(Duration.ofSeconds(30));
        new ModelsStorage(settings).mountInto(spec);
        backend.passAssignedDevices(spec, config.devices());
        return spec.build();
    }

    @Override
    public Settings withImage(Settings settings, String image) {
        return settings.with(OllamaSettings.IMAGE, Objects.requireNonNull(image, "image"));
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        return new OllamaApi(connection).installed().stream().map(TaggedModel::name).toList();
    }

    @Override
    public Html renderPanel(LlmServiceConfig config, ServiceConnection connection, PageContext context) {
        OllamaApi api = new OllamaApi(connection);
        return context.render("panel", Map.of("serviceId", config.id(), "installed", api.installed(),
                "loaded", api.loaded(), "pulls", jobs.progressOf(config.id()), "live", jobs.anyRunning(config.id()),
                "cancellable", jobs.cancellableJobs(config.id()), "contextLengths", OllamaSettings.CONTEXT_LENGTHS,
                "startupModels", new OllamaSettings(config.settings()).startupModels().names(),
                "suggestions", new ModelSuggestions().names(),
                "quantizations", new OllamaSettings(config.settings()).quantizedVariants() ? OllamaSettings.QUANTIZATIONS : List.of()));
    }

    @Override
    public Optional<Html> renderSummary(LlmServiceConfig config, ServiceConnection connection, PageContext context) {
        return Optional.of(context.render("summary", Map.of("loaded", new OllamaApi(connection).loaded())));
    }

    @Override
    public Optional<Html> renderStoppedPanel(LlmServiceConfig config, PageContext context) {
        return Optional.of(context.render("stopped-panel", Map.of("suggestions", new ModelSuggestions().names())));
    }

    @Override
    public ActionResult act(LlmServiceConfig config, String action, FormData form, ServiceConnection connection,
            PageContext context) {
        if (action.equals("cancel")) {
            String job = form.first("job").orElse("");
            return jobs.cancel(config.id(), job) ? new ActionResult(true, "Cancelling " + job)
                    : new ActionResult(false, job + " cannot be cancelled");
        }
        if (action.equals("dismiss")) {
            jobs.dismiss(config.id(), form.first("job").orElse(""));
            return new ActionResult(true, "Dismissed");
        }
        String model = form.first("model").orElse("").strip();
        if (!new ModelName(model).isValid()) {
            return new ActionResult(false, "Invalid model name: " + model);
        }
        OllamaApi api = new OllamaApi(connection);
        KeepAlive keepAlive = new KeepAlive(new OllamaSettings(config.settings()).value(OllamaSettings.KEEP_ALIVE));
        return switch (action) {
            case "load" -> background(config, "load " + model, status -> api.load(model, keepAlive, status), "Loading " + model);
            case "unload" -> result(api.unload(model), "Unloaded " + model);
            case "variant" -> variant(config, api, model, form, context);
            case "load-on-startup" -> loadOnStartup(config, model, form.first("enabled").filter("true"::equals).isPresent());
            default -> new ActionResult(false, "Unknown action " + action);
        };
    }

    @Override
    public void ready(LlmServiceConfig service, ServiceConnection connection) {
        OllamaApi api = new OllamaApi(connection);
        KeepAlive keepAlive = new KeepAlive(new OllamaSettings(service.settings()).value(OllamaSettings.KEEP_ALIVE));
        new OllamaSettings(service.settings()).startupModels().names()
                .forEach(model -> jobs.start(service.id(), "load " + model, status -> api.load(model, keepAlive, status)));
    }

    private ActionResult loadOnStartup(LlmServiceConfig config, String model, boolean enabled) {
        String changed = new OllamaSettings(config.settings()).startupModels().with(model, enabled);
        String message = enabled ? model + " is loaded whenever the service starts" : model + " is no longer loaded on startup";
        return new ActionResult(true, message, Map.of(OllamaSettings.LOAD_ON_STARTUP, changed));
    }

    private ActionResult background(LlmServiceConfig config, String job, Function<JobStatus, HttpResult> work,
            String started) {
        return started(jobs.start(config.id(), job, work), job, started);
    }

    private ActionResult cancellableBackground(LlmServiceConfig config, String job, Function<JobStatus, HttpResult> work,
            String started) {
        return started(jobs.startCancellable(config.id(), job, work), job, started);
    }

    private ActionResult started(boolean launched, String job, String message) {
        return launched ? new ActionResult(true, message + " in the background")
                : new ActionResult(false, job + " is already running");
    }

    private ActionResult variant(LlmServiceConfig config, OllamaApi api, String from, FormData form, PageContext context) {
        String name = form.first("name").orElse("").strip();
        Optional<String> contextLength = form.first("context-length").map(String::strip).filter(text -> !text.isEmpty());
        Optional<String> batchSize = form.first("batch-size").map(String::strip).filter(text -> !text.isEmpty());
        Optional<String> quantization = form.first("quantize").map(String::strip).filter(text -> !text.isEmpty());
        if (!new ModelName(name).isValid()) {
            return new ActionResult(false, "A variant needs a model name");
        }
        if (contextLength.isPresent() && !contextLength.get().matches("\\d{3,7}")) {
            return new ActionResult(false, "The context length must be a number");
        }
        if (batchSize.isPresent() && !batchSize.get().matches("[1-9]\\d{0,4}")) {
            return new ActionResult(false, "The prompt batch size must be 1 to 99999");
        }
        if (quantization.isPresent() && (!new OllamaSettings(config.settings()).quantizedVariants()
                || !OllamaSettings.QUANTIZATIONS.contains(quantization.get()))) {
            return new ActionResult(false, "Unknown quantization " + quantization.get());
        }
        VariantChanges changes = new VariantChanges(contextLength.map(Integer::parseInt), batchSize.map(Integer::parseInt), quantization);
        if (changes.isEmpty()) {
            return new ActionResult(false, "A variant needs another context length, prompt batch size or quantization");
        }
        if (changes.quantization().isPresent()) {
            QuantizedVariant quantized = new QuantizedVariant(api, context, new OllamaSettings(config.settings()));
            return cancellableBackground(config, "create " + name, status -> quantized.create(name, from, changes, status),
                    "Quantizing " + from + " to " + changes.quantization().get() + " as " + name);
        }
        return cancellableBackground(config, "create " + name, status -> api.createVariant(name, from, changes, status),
                "Creating " + name + " from " + from);
    }

    private ActionResult result(HttpResult result, String success) {
        return result.isSuccess() ? new ActionResult(true, success)
                : new ActionResult(false, "Ollama answered " + result.status() + ": " + result.body());
    }

    private Html settingsPage(OllamaSettings settings, List<String> errors, PageContext context) {
        Map<String, Object> variables = settings.variables();
        variables.put("errors", errors);
        variables.put("backend", backend.displayName());
        return context.render("settings", variables);
    }

    @Override
    public Set<ApiFlavor> apis() {
        return Set.of(ApiFlavor.ANTHROPIC, ApiFlavor.OPENAI);
    }

    @Override
    public String storagePath() {
        return ModelsStorage.TARGET;
    }

    @Override
    public List<String> listCommand(LlmServiceConfig config, CommandSite site) {
        return new ModelCommands(site).list();
    }

    @Override
    public List<InstalledModel> installedModels(String listOutput) {
        return new ModelList(listOutput).models();
    }

    @Override
    public List<String> installCommand(LlmServiceConfig config, CommandSite site, String model) {
        return new ModelCommands(site).install(model);
    }

    @Override
    public Optional<ModelProgress> installProgress(String line) {
        return new PullProgress(line).progress();
    }

    @Override
    public List<String> removeCommand(LlmServiceConfig config, CommandSite site, String model) {
        return new ModelCommands(site).remove(model);
    }

    @Override
    public Optional<String> invalidModelName(String model) {
        return new ModelName(model).problem();
    }

    @Override
    public List<String> suggestedModels(LlmServiceConfig config) {
        return new ModelSuggestions().names();
    }

    @Override
    public Set<String> loadedModels(ServiceConnection connection) {
        return new OllamaApi(connection).loaded().stream().map(LoadedModel::name).collect(Collectors.toUnmodifiableSet());
    }
}
