package com.linkintersystems.myai.plugins.searxngmcp;

import static org.assertj.core.api.Assertions.assertThat;

import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.ImageBuildContext;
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
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SearxngMcpPluginComponentTest {

    private static final int TAR_BLOCK = 512;

    private final LlmServiceType type = new SearxngMcpPlugin().llmServiceTypes().getFirst();

    @Test
    void runsTheMcpServerAtItsRootAgainstTheSearxngService() {
        ContainerSpec spec = ((ManagedLlmServiceType) type).containerSpec(config(type.defaultSettings()));

        assertThat(spec.apiPort()).isEqualTo(8000);
        assertThat(spec.environment()).containsEntry("SEARXNG_URL", "http://searxng:8080").containsEntry("MCP_HTTP_PATH", "/")
                .containsEntry("MCP_DNS_REBINDING_PROTECTION", "false");
        assertThat(((ManagedLlmServiceType) type).needsLlmDevices()).isFalse();
        assertThat(type.apis()).isEmpty();
    }

    @Test
    void buildsTheBundledImageFromTheMcpServerBuildContextTaggedByItsContent() throws IOException {
        ContainerSpec spec = ((ManagedLlmServiceType) type).containerSpec(config(type.defaultSettings()));

        assertThat(spec.image()).matches("myai-searxng-mcp:[0-9a-f]{12}");
        assertThat(spec.buildContext()).isPresent();
        assertThat(entryNames(spec.buildContext().get())).contains("Dockerfile", "requirements.txt", "searxng_mcp.py");
    }

    @Test
    void runsACustomImageWithoutBuildingIt() {
        ContainerSpec spec = ((ManagedLlmServiceType) type).containerSpec(config(type.defaultSettings().with("image", "my/mcp:2")));

        assertThat(spec.image()).isEqualTo("my/mcp:2");
        assertThat(spec.buildContext()).isEmpty();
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

    @Test
    void savesAnEmptyImageForTheBundledOne() {
        SubmitResult saved = type.settingsPage().submit(config(type.defaultSettings()),
                new FormData(Map.of("image", List.of(" "), "searxng-url", List.of("http://search:8080"))), new NoPages());

        assertThat(saved).isInstanceOf(SubmitResult.Saved.class);
    }

    private List<String> entryNames(ImageBuildContext context) throws IOException {
        List<String> names = new ArrayList<>();
        try (InputStream tar = context.open()) {
            byte[] header = tar.readNBytes(TAR_BLOCK);
            while (header.length == TAR_BLOCK && header[0] != 0) {
                names.add(new String(header, 0, 100, StandardCharsets.US_ASCII).replace("\0", ""));
                long size = Long.parseLong(new String(header, 124, 11, StandardCharsets.US_ASCII).trim(), 8);
                tar.skipNBytes((size + TAR_BLOCK - 1) / TAR_BLOCK * TAR_BLOCK);
                header = tar.readNBytes(TAR_BLOCK);
            }
        }
        return names;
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
