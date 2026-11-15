package com.linkintersystems.myai.plugins.openwebui;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.RouterAccess;
import com.linkintersystems.myai.plugin.api.RouterClient;
import com.linkintersystems.myai.plugin.api.RoutingTarget;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import com.linkintersystems.myai.plugin.api.WebInterfaces;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class OpenWebUiPluginComponentTest {

    private final LlmServiceType type = new OpenWebUiPlugin().llmServiceTypes().getFirst();
    private final RouterAccess access = new RouterAccess("http://myai:8080/router", new Secret("myai_svc_s1_abc"));

    @Test
    void runsOpenWebUiWithoutItsOwnLoginAndOllamaWithAGeneratedSecretKeyAndItsDataVolume() {
        ContainerSpec spec = ((ManagedLlmServiceType) type).containerSpec(config(type.defaultSettings()));

        assertThat(spec.image()).isEqualTo("ghcr.io/open-webui/open-webui:main");
        assertThat(spec.apiPort()).isEqualTo(8080);
        assertThat(spec.environment()).containsEntry("WEBUI_AUTH", "False").containsEntry("ENABLE_OLLAMA_API", "False")
                .containsKey("WEBUI_SECRET_KEY");
        assertThat(spec.volumes()).singleElement().satisfies(volume -> assertThat(volume.target()).isEqualTo("/app/backend/data"));
        assertThat(type.defaultSettings().secret("secret-key")).isNotEqualTo(type.defaultSettings().secret("secret-key"));
    }

    @Test
    void usesTheRouterWithTheTokenMyaiCreatedUnlessOneIsSetInTheSettings() {
        RouterClient client = (RouterClient) type;

        assertThat(client.routerEnvironment(config(type.defaultSettings()), access)).isEqualTo(Map.of(
                "OPENAI_API_BASE_URL", "http://myai:8080/router/v1", "OPENAI_API_KEY", "myai_svc_s1_abc"));
        Settings ownToken = type.defaultSettings().withSecret("router-token", new Secret("myai_user_token"));
        assertThat(client.routerEnvironment(config(ownToken), access)).containsEntry("OPENAI_API_KEY", "myai_user_token");
    }

    @Test
    void exportsItsWebInterfaceByDefaultAndSavesItsSettings() {
        LlmServiceConfig config = config(type.defaultSettings());
        assertThat(((WebInterfaces) type).webInterfaces()).containsExactly(new WebInterfaceDefinition("web", "Web UI", "/", true));

        SubmitResult result = type.settingsPage().submit(config, new FormData(Map.of("image", List.of("my/webui:1"),
                "data-path", List.of("/srv/ai/open-webui"), "router-token", List.of("t0ken"))), new NoPages());

        assertThat(result).isInstanceOfSatisfying(SubmitResult.Saved.class, saved -> {
            assertThat(saved.settings().get("data-path")).contains("/srv/ai/open-webui");
            assertThat(saved.settings().secret("router-token")).contains(new Secret("t0ken"));
        });
    }

    @Test
    void runsThePickedImageVersion() {
        Settings picked = ((ImageVersioning) type).withImage(type.defaultSettings(), "ghcr.io/open-webui/open-webui:0.7.0");

        assertThat(((ManagedLlmServiceType) type).containerSpec(config(picked)).image()).isEqualTo("ghcr.io/open-webui/open-webui:0.7.0");
    }

    private LlmServiceConfig config(Settings settings) {
        return new LlmServiceConfig("s1", "Open WebUI", settings, List.of());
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
