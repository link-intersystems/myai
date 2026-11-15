package com.linkintersystems.myai.plugins.openwebui;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.ContainerVolume;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.HostMount;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.RouterAccess;
import com.linkintersystems.myai.plugin.api.RouterClient;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import com.linkintersystems.myai.plugin.api.WebInterface;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

final class OpenWebUiServiceType implements ManagedLlmServiceType, ImageVersioning, SettingsPage<LlmServiceConfig>, RouterClient, WebInterface {

    private static final int PORT = 8080;
    private static final String DEFAULT_IMAGE = "ghcr.io/open-webui/open-webui:main";

    @Override
    public TypeId id() {
        return new TypeId("open-webui");
    }

    @Override
    public String displayName() {
        return "Open WebUI";
    }

    @Override
    public Settings defaultSettings() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return new Settings(Map.of(OpenWebUiSettings.IMAGE, DEFAULT_IMAGE, OpenWebUiSettings.WEB_INTERFACE, "true"),
                Map.of(OpenWebUiSettings.SECRET_KEY, new Secret(HexFormat.of().formatHex(key))));
    }

    @Override
    public SettingsPage<LlmServiceConfig> settingsPage() {
        return this;
    }

    @Override
    public Html render(LlmServiceConfig subject, PageContext context) {
        return page(new OpenWebUiSettings(subject.settings()), List.of(), context);
    }

    @Override
    public SubmitResult submit(LlmServiceConfig subject, FormData form, PageContext context) {
        OpenWebUiSettings.Validated validated = new OpenWebUiSettings(subject.settings()).parse(form);
        if (!validated.isValid()) {
            return new SubmitResult.Invalid(page(new OpenWebUiSettings(validated.settings()), validated.errors(), context));
        }
        return new SubmitResult.Saved(validated.settings());
    }

    @Override
    public boolean needsLlmDevices() {
        return false;
    }

    @Override
    public ContainerSpec containerSpec(LlmServiceConfig config) {
        OpenWebUiSettings settings = new OpenWebUiSettings(config.settings());
        ContainerSpec.Builder spec = new ContainerSpec.Builder(settings.image(), PORT)
                .environment("WEBUI_AUTH", "False")
                .environment("ENABLE_OLLAMA_API", "False")
                .environment("ENABLE_WEBSOCKET_SUPPORT", "False")
                .stopTimeout(Duration.ofSeconds(30));
        settings.secretKey().ifPresent(key -> spec.environment("WEBUI_SECRET_KEY", key.reveal()));
        settings.dataPath().ifPresentOrElse(
                path -> spec.hostMount(new HostMount(path, "/app/backend/data", false)),
                () -> spec.volume(new ContainerVolume("data", "/app/backend/data", false)));
        return spec.build();
    }

    @Override
    public Settings withImage(Settings settings, String image) {
        return settings.with(OpenWebUiSettings.IMAGE, Objects.requireNonNull(image, "image"));
    }

    @Override
    public Map<String, String> routerEnvironment(LlmServiceConfig config, RouterAccess access) {
        Secret token = new OpenWebUiSettings(config.settings()).routerToken().orElse(access.token());
        return Map.of("OPENAI_API_BASE_URL", access.baseUrl() + "/v1", "OPENAI_API_KEY", token.reveal());
    }

    @Override
    public Optional<String> webInterfacePath(LlmServiceConfig config) {
        return new OpenWebUiSettings(config.settings()).webInterface() ? Optional.of("/") : Optional.empty();
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        return List.of();
    }

    @Override
    public Set<ApiFlavor> apis() {
        return Set.of();
    }

    private Html page(OpenWebUiSettings settings, List<String> errors, PageContext context) {
        return context.render("settings", Map.of("image", settings.image(), "dataPath", settings.dataPath().orElse(""),
                "webInterfaceOn", settings.webInterface(), "routerTokenSet", settings.routerToken().isPresent(), "errors", errors));
    }
}
