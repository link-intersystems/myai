package com.linkintersystems.myai.plugins.searxngmcp;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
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

class SearxngMcpPluginComponentTest {

    private final LlmServiceType type = new SearxngMcpPlugin().llmServiceTypes().getFirst();

    @Test
    void runsTheMcpServerAtItsRootAgainstTheSearxngService() {
        ContainerSpec spec = ((ManagedLlmServiceType) type).containerSpec(config(type.defaultSettings()));

        assertThat(spec.image()).isEqualTo("myai-searxng-mcp:latest");
        assertThat(spec.apiPort()).isEqualTo(8000);
        assertThat(spec.environment()).containsEntry("SEARXNG_URL", "http://searxng:8080").containsEntry("MCP_HTTP_PATH", "/")
                .containsEntry("MCP_DNS_REBINDING_PROTECTION", "false");
        assertThat(((ManagedLlmServiceType) type).needsLlmDevices()).isFalse();
        assertThat(type.apis()).isEmpty();
    }

    @Test
    void exportsTheMcpEndpointAsTheWebInterfaceMcp() {
        assertThat(((WebInterfaces) type).webInterfaces()).containsExactly(new WebInterfaceDefinition("mcp", "MCP", "/", true));
    }

    @Test
    void savesTheImageAndTheSearxngAddressAndRejectsAnAddressThatIsNoUrl() {
        SubmitResult saved = type.settingsPage().submit(config(type.defaultSettings()),
                new FormData(Map.of("image", List.of("my/mcp:2"), "searxng-url", List.of("http://search:8080"))), new NoPages());
        SubmitResult invalid = type.settingsPage().submit(config(type.defaultSettings()),
                new FormData(Map.of("image", List.of("my/mcp:2"), "searxng-url", List.of("search"))), new NoPages());

        assertThat(saved).isInstanceOfSatisfying(SubmitResult.Saved.class,
                result -> assertThat(result.settings().get("searxng-url")).contains("http://search:8080"));
        assertThat(invalid).isInstanceOf(SubmitResult.Invalid.class);
    }

    private LlmServiceConfig config(Settings settings) {
        return new LlmServiceConfig("s1", "SearXNG MCP", settings, List.of());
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
