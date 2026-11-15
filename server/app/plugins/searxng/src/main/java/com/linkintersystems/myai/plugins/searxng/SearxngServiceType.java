package com.linkintersystems.myai.plugins.searxng;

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
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import com.linkintersystems.myai.plugin.api.WebInterfaces;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

final class SearxngServiceType implements ManagedLlmServiceType, ImageVersioning, SettingsPage<LlmServiceConfig>, WebInterfaces {

    private static final int PORT = 8080;
    private static final String DEFAULT_IMAGE = "docker.io/searxng/searxng:latest";
    private static final String GENERATED_SETTINGS_PATH = "/tmp/searxng-settings.yml";
    private static final String WRITE_SETTINGS_AND_START =
            "printf '%s' \"$SEARXNG_SETTINGS_YML\" > \"$SEARXNG_SETTINGS_PATH\" && exec /usr/local/searxng/entrypoint.sh";
    private static final String GENERATED_SETTINGS = """
            use_default_settings: true

            server:
              image_proxy: true

            search:
              formats:
                - html
                - json
            """;

    @Override
    public TypeId id() {
        return new TypeId("searxng");
    }

    @Override
    public String displayName() {
        return "SearXNG";
    }

    @Override
    public Settings defaultSettings() {
        byte[] key = new byte[32];
        new SecureRandom().nextBytes(key);
        return new Settings(Map.of(SearxngSettings.IMAGE, DEFAULT_IMAGE),
                Map.of(SearxngSettings.SECRET_KEY, new Secret(HexFormat.of().formatHex(key))));
    }

    @Override
    public SettingsPage<LlmServiceConfig> settingsPage() {
        return this;
    }

    @Override
    public Html render(LlmServiceConfig subject, PageContext context) {
        return page(new SearxngSettings(subject.settings()), List.of(), context);
    }

    @Override
    public SubmitResult submit(LlmServiceConfig subject, FormData form, PageContext context) {
        SearxngSettings.Validated validated = new SearxngSettings(subject.settings()).parse(form);
        if (!validated.isValid()) {
            return new SubmitResult.Invalid(page(new SearxngSettings(validated.settings()), validated.errors(), context));
        }
        return new SubmitResult.Saved(validated.settings());
    }

    @Override
    public boolean needsLlmDevices() {
        return false;
    }

    @Override
    public ContainerSpec containerSpec(LlmServiceConfig config) {
        SearxngSettings settings = new SearxngSettings(config.settings());
        ContainerSpec.Builder spec = new ContainerSpec.Builder(settings.image(), PORT)
                .volume(new ContainerVolume("cache", "/var/cache/searxng", false))
                .stopTimeout(Duration.ofSeconds(10));
        settings.secretKey().ifPresent(key -> spec.environment("SEARXNG_SECRET", key.reveal()));
        settings.configPath().ifPresentOrElse(
                path -> spec.hostMount(new HostMount(path, "/etc/searxng", false)),
                () -> useGeneratedSettings(spec));
        return spec.build();
    }

    @Override
    public Settings withImage(Settings settings, String image) {
        return settings.with(SearxngSettings.IMAGE, Objects.requireNonNull(image, "image"));
    }

    @Override
    public List<WebInterfaceDefinition> webInterfaces() {
        return List.of(new WebInterfaceDefinition("web", "Web UI", "/", true));
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        return List.of();
    }

    @Override
    public Set<ApiFlavor> apis() {
        return Set.of();
    }

    private void useGeneratedSettings(ContainerSpec.Builder spec) {
        spec.entrypoint(List.of("sh", "-c", WRITE_SETTINGS_AND_START))
                .environment("SEARXNG_SETTINGS_PATH", GENERATED_SETTINGS_PATH)
                .environment("SEARXNG_SETTINGS_YML", GENERATED_SETTINGS);
    }

    private Html page(SearxngSettings settings, List<String> errors, PageContext context) {
        return context.render("settings", Map.of("image", settings.image(), "configPath", settings.configPath().orElse(""),
                "errors", errors));
    }
}
