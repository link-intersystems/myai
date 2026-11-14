package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.ActionResult;
import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.ContainerVolume;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.HostMount;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.ServicePanel;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

final class OllamaServiceType implements ManagedLlmServiceType, SettingsPage<LlmServiceConfig>, ServicePanel {

    private static final int API_PORT = 11434;
    private static final String MODELS_TARGET = "/root/.ollama/models";
    private static final Pattern MODEL_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._:/-]{0,199}");

    private final OllamaBackend backend;
    private final OllamaPulls pulls;

    OllamaServiceType(OllamaBackend backend, OllamaPulls pulls) {
        this.backend = Objects.requireNonNull(backend, "backend");
        this.pulls = Objects.requireNonNull(pulls, "pulls");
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
        settings.modelsPath().ifPresentOrElse(
                path -> spec.hostMount(new HostMount(path, MODELS_TARGET, false)),
                () -> spec.volume(new ContainerVolume("models", MODELS_TARGET, false)));
        backend.passAssignedDevices(spec, config.devices());
        return spec.build();
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        return new OllamaApi(connection).installed().stream().map(InstalledModel::name).toList();
    }

    @Override
    public Html renderPanel(LlmServiceConfig config, ServiceConnection connection, PageContext context) {
        OllamaApi api = new OllamaApi(connection);
        return context.render("panel", Map.of("serviceId", config.id(), "installed", api.installed(),
                "loaded", api.loaded(), "pulls", pulls.progressOf(config.id()), "contextLengths", OllamaSettings.CONTEXT_LENGTHS));
    }

    @Override
    public ActionResult act(LlmServiceConfig config, String action, FormData form, ServiceConnection connection,
            PageContext context) {
        String model = form.first("model").orElse("").strip();
        if (!MODEL_NAME.matcher(model).matches()) {
            return new ActionResult(false, "Invalid model name: " + model);
        }
        OllamaApi api = new OllamaApi(connection);
        return switch (action) {
            case "pull" -> pulls.start(config.id(), model, connection)
                    ? new ActionResult(true, "Pulling " + model + " in the background")
                    : new ActionResult(false, model + " is already being pulled");
            case "dismiss" -> dismissed(config, model);
            case "delete" -> result(api.delete(model), "Deleted " + model);
            case "load" -> result(api.load(model, new OllamaSettings(config.settings()).value(OllamaSettings.KEEP_ALIVE)),
                    "Loaded " + model);
            case "unload" -> result(api.unload(model), "Unloaded " + model);
            case "variant" -> variant(api, model, form);
            default -> new ActionResult(false, "Unknown action " + action);
        };
    }

    private ActionResult dismissed(LlmServiceConfig config, String model) {
        pulls.dismiss(config.id(), model);
        return new ActionResult(true, "Dismissed " + model);
    }

    private ActionResult variant(OllamaApi api, String from, FormData form) {
        String name = form.first("name").orElse("").strip();
        String contextLength = form.first("context-length").orElse("").strip();
        if (!MODEL_NAME.matcher(name).matches() || !contextLength.matches("\\d{3,7}")) {
            return new ActionResult(false, "A variant needs a model name and a context length");
        }
        return result(api.createVariant(name, from, Integer.parseInt(contextLength)),
                "Created " + name + " from " + from + " with context " + contextLength);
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
}
