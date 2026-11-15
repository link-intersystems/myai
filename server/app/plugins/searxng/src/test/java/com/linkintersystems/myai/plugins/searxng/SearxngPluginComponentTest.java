package com.linkintersystems.myai.plugins.searxng;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.RoutingTarget;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import com.linkintersystems.myai.plugin.api.WebInterfaces;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SearxngPluginComponentTest {

    private final LlmServiceType type = new SearxngPlugin().llmServiceTypes().getFirst();

    @Test
    void writesItsGeneratedSettingsWithJsonResultsBeforeSearxngStartsAndKeepsItsCacheInAVolume() {
        ContainerSpec spec = containerSpec(type.defaultSettings());

        assertThat(spec.image()).isEqualTo("docker.io/searxng/searxng:latest");
        assertThat(spec.apiPort()).isEqualTo(8080);
        assertThat(spec.entrypoint()).containsExactly("sh", "-c",
                "printf '%s' \"$SEARXNG_SETTINGS_YML\" > \"$SEARXNG_SETTINGS_PATH\" && exec /usr/local/searxng/entrypoint.sh");
        assertThat(spec.environment()).containsEntry("SEARXNG_SETTINGS_PATH", "/tmp/searxng-settings.yml")
                .hasEntrySatisfying("SEARXNG_SETTINGS_YML", yaml -> assertThat(yaml)
                        .contains("use_default_settings: true", "image_proxy: true", "- json")
                        .doesNotContain("secret_key"))
                .containsKey("SEARXNG_SECRET");
        assertThat(spec.volumes()).singleElement().satisfies(volume -> assertThat(volume.target()).isEqualTo("/var/cache/searxng"));
        assertThat(type.defaultSettings().secret("secret-key")).isNotEqualTo(type.defaultSettings().secret("secret-key"));
    }

    @Test
    void usesTheSettingsFromAHostDirectoryInsteadWhenOneIsSet() {
        ContainerSpec spec = containerSpec(type.defaultSettings().with("config-path", "/srv/ai/searxng"));

        assertThat(spec.entrypoint()).isEmpty();
        assertThat(spec.environment()).doesNotContainKeys("SEARXNG_SETTINGS_YML", "SEARXNG_SETTINGS_PATH").containsKey("SEARXNG_SECRET");
        assertThat(spec.hostMounts()).singleElement().satisfies(mount -> {
            assertThat(mount.hostPath()).isEqualTo("/srv/ai/searxng");
            assertThat(mount.target()).isEqualTo("/etc/searxng");
        });
    }

    @Test
    void servesNoModelsAndExportsItsWebInterfaceByDefault() {
        LlmServiceConfig config = config(type.defaultSettings());
        assertThat(type.apis()).isEmpty();
        assertThat(((WebInterfaces) type).webInterfaces()).containsExactly(new WebInterfaceDefinition("web", "Web UI", "/", true));

        SubmitResult result = type.settingsPage().submit(config, new FormData(Map.of("image", List.of("my/searxng:1"),
                "config-path", List.of("/srv/ai/searxng"))), new NoPages());

        assertThat(result).isInstanceOfSatisfying(SubmitResult.Saved.class, saved -> {
            assertThat(saved.settings().get("image")).contains("my/searxng:1");
            assertThat(saved.settings().get("config-path")).contains("/srv/ai/searxng");
            assertThat(saved.settings().secret("secret-key")).isEqualTo(config.settings().secret("secret-key"));
        });
    }

    @Test
    void rejectsARelativeConfigPath() {
        SubmitResult result = type.settingsPage().submit(config(type.defaultSettings()),
                new FormData(Map.of("image", List.of("my/searxng:1"), "config-path", List.of("searxng"))), new NoPages());

        assertThat(result).isInstanceOf(SubmitResult.Invalid.class);
    }

    private ContainerSpec containerSpec(Settings settings) {
        return ((ManagedLlmServiceType) type).containerSpec(config(settings));
    }

    @Test
    void runsThePickedImageVersion() {
        Settings picked = ((ImageVersioning) type).withImage(type.defaultSettings(), "docker.io/searxng/searxng:2026.11.1-abc123");

        assertThat(((ManagedLlmServiceType) type).containerSpec(config(picked)).image()).isEqualTo("docker.io/searxng/searxng:2026.11.1-abc123");
    }

    private LlmServiceConfig config(Settings settings) {
        return new LlmServiceConfig("s1", "SearXNG", settings, List.of());
    }

    private static final class NoPages implements PageContext {

        @Override
        public Html render(String template, Map<String, Object> variables) {
            return new Html(template);
        }

        @Override
        public List<RoutingTarget> services() {
            return List.of();
        }

        @Override
        public List<String> modelsOf(String service) {
            return List.of();
        }

        @Override
        public Optional<ServiceConnection> connectionTo(String service) {
            return Optional.empty();
        }
    }
}
