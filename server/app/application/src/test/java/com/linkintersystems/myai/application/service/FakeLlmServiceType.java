package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.ActionResult;
import com.linkintersystems.myai.plugin.api.BearerAuthenticated;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.ServiceListener;
import com.linkintersystems.myai.plugin.api.ServicePanel;
import com.linkintersystems.myai.plugin.api.TaskResult;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import com.linkintersystems.myai.plugin.api.WebInterfaces;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class FakeLlmServiceType implements ManagedLlmServiceType, SettingsPage<LlmServiceConfig>, ServicePanel,
        BearerAuthenticated, WebInterfaces, ImageVersioning, ServiceListener {

    private final List<String> events = new ArrayList<>();

    @Override
    public TypeId id() {
        return new TypeId("fake");
    }

    @Override
    public String displayName() {
        return "Fake";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of("context", "4096"), Map.of());
    }

    @Override
    public SettingsPage<LlmServiceConfig> settingsPage() {
        return this;
    }

    @Override
    public Html render(LlmServiceConfig subject, PageContext context) {
        Settings settings = subject.settings();
        return new Html("context=" + settings.get("context").orElse("") + " token="
                + settings.secret("token").map(token -> token.isRedacted() ? "set" : token.reveal()).orElse("unset")
                + " devices=" + subject.devices().size());
    }

    @Override
    public SubmitResult submit(LlmServiceConfig subject, FormData form, PageContext context) {
        String contextSize = form.first("context").orElse("");
        if (!contextSize.matches("\\d+")) {
            return new SubmitResult.Invalid(new Html("context must be a number"));
        }
        Settings settings = form.first("web").map(path -> subject.settings().with("web", path)).orElse(subject.settings())
                .with("context", contextSize);
        String token = form.first("token").orElse("");
        return new SubmitResult.Saved(token.isEmpty() ? settings : settings.withSecret("token", new Secret(token)));
    }

    @Override
    public ContainerSpec containerSpec(LlmServiceConfig config) {
        ContainerSpec.Builder spec = new ContainerSpec.Builder(config.settings().get("image").orElse("fake/llm:1"), 8000)
                .environment("CONTEXT", config.settings().get("context").orElse(""))
                .buildContext(InputStream::nullInputStream);
        config.settings().secret("token").ifPresent(token -> spec.environment("TOKEN", token.reveal()));
        config.devices().forEach(device -> device.deviceNodes().forEach(spec::deviceNode));
        return spec.build();
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        return List.of("fake-model");
    }

    @Override
    public Html renderPanel(LlmServiceConfig config, ServiceConnection connection, PageContext context) {
        return new Html("loaded: " + connection.get("/models").body());
    }

    @Override
    public ActionResult act(LlmServiceConfig config, String action, FormData form, ServiceConnection connection,
            PageContext context) {
        String model = form.first("model").orElse("");
        if (action.equals("task")) {
            List<String> lines = new ArrayList<>();
            TaskResult result = context.runTask(new ContainerSpec.Builder("busybox", 80).build(), lines::add);
            return new ActionResult(result.succeeded(), String.join(",", lines));
        }
        if (action.equals("remember")) {
            return new ActionResult(true, "remembered " + model, Map.of("remembered", model));
        }
        boolean pulled = connection.post("/" + action, "{\"model\":\"" + model + "\"}").isSuccess();
        return new ActionResult(pulled, action + " " + model);
    }

    @Override
    public Optional<Html> renderStoppedPanel(LlmServiceConfig config, PageContext context) {
        return Optional.of(new Html("stopped panel of " + config.id()));
    }

    @Override
    public List<WebInterfaceDefinition> webInterfaces() {
        return List.of(new WebInterfaceDefinition("ui", "UI", "/ui", false),
                new WebInterfaceDefinition("admin", "Admin", "/", Optional.of(9000), false));
    }

    @Override
    public Optional<String> bearerToken(LlmServiceConfig config) {
        return config.settings().secret("token").map(Secret::reveal);
    }

    @Override
    public Set<ApiFlavor> apis() {
        return Set.of(ApiFlavor.ANTHROPIC, ApiFlavor.OPENAI);
    }

    @Override
    public Settings withImage(Settings settings, String image) {
        return settings.with("image", image);
    }

    @Override
    public synchronized void created(LlmServiceConfig service) {
        events.add("created " + service.name());
    }

    @Override
    public synchronized void changed(LlmServiceConfig service) {
        events.add("changed " + service.name() + " remembered=" + service.settings().get("remembered").orElse(""));
    }

    @Override
    public synchronized void started(LlmServiceConfig service) {
        events.add("started " + service.name());
    }

    @Override
    public synchronized void ready(LlmServiceConfig service, ServiceConnection connection) {
        events.add("ready " + service.name());
    }

    @Override
    public synchronized void stopped(LlmServiceConfig service) {
        events.add("stopped " + service.name());
    }

    @Override
    public synchronized void removed(LlmServiceConfig service) {
        events.add("removed " + service.name());
    }

    public synchronized List<String> events() {
        return List.copyOf(events);
    }
}
