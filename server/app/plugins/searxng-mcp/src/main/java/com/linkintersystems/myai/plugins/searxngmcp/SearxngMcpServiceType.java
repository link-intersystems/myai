package com.linkintersystems.myai.plugins.searxngmcp;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import com.linkintersystems.myai.plugin.api.WebInterfaces;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class SearxngMcpServiceType implements ManagedLlmServiceType, SettingsPage<LlmServiceConfig>, WebInterfaces {

    private static final int PORT = 8000;
    private static final String DEFAULT_SEARXNG_URL = "http://searxng:8080";

    @Override
    public TypeId id() {
        return new TypeId("searxng-mcp");
    }

    @Override
    public String displayName() {
        return "SearXNG MCP";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of(SearxngMcpSettings.SEARXNG_URL, DEFAULT_SEARXNG_URL),
                Map.of());
    }

    @Override
    public SettingsPage<LlmServiceConfig> settingsPage() {
        return this;
    }

    @Override
    public Html render(LlmServiceConfig subject, PageContext context) {
        return page(new SearxngMcpSettings(subject.settings()), List.of(), context);
    }

    @Override
    public SubmitResult submit(LlmServiceConfig subject, FormData form, PageContext context) {
        SearxngMcpSettings.Validated validated = new SearxngMcpSettings(subject.settings()).parse(form);
        if (!validated.isValid()) {
            return new SubmitResult.Invalid(page(new SearxngMcpSettings(validated.settings()), validated.errors(), context));
        }
        return new SubmitResult.Saved(validated.settings());
    }

    @Override
    public boolean needsLlmDevices() {
        return false;
    }

    @Override
    public ContainerSpec containerSpec(LlmServiceConfig config) {
        SearxngMcpSettings settings = new SearxngMcpSettings(config.settings());
        return image(settings)
                .environment("SEARXNG_URL", settings.searxngUrl())
                .environment("MCP_HTTP_PATH", "/")
                .environment("MCP_DNS_REBINDING_PROTECTION", "false")
                .stopTimeout(Duration.ofSeconds(10))
                .build();
    }

    @Override
    public List<WebInterfaceDefinition> webInterfaces() {
        return List.of(new WebInterfaceDefinition("mcp", "MCP", "/", true));
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        return List.of();
    }

    @Override
    public Set<ApiFlavor> apis() {
        return Set.of();
    }

    private ContainerSpec.Builder image(SearxngMcpSettings settings) {
        return settings.customImage()
                .map(image -> new ContainerSpec.Builder(image, PORT))
                .orElseGet(this::bundledImage);
    }

    private ContainerSpec.Builder bundledImage() {
        BundledImage bundled = new BundledImage();
        return new ContainerSpec.Builder(bundled.image(), PORT).buildContext(bundled);
    }

    private Html page(SearxngMcpSettings settings, List<String> errors, PageContext context) {
        return context.render("settings", Map.of("image", settings.image(), "bundledImage", new BundledImage().image(),
                "searxngUrl", settings.searxngUrl(), "errors", errors));
    }
}
