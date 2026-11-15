package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.RouterAccess;
import com.linkintersystems.myai.plugin.api.RouterClient;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class FakeRouterClientSpec implements LlmServiceType, RouterClient {

    ContainerSpec spec() {
        return new ContainerSpec.Builder("chat-ui", 8080).environment("OWN", "kept").build();
    }

    LlmServiceConfig config(LlmServiceId service) {
        return new LlmServiceConfig(service.value(), "Open WebUI", new Settings(Map.of(), Map.of()), List.of());
    }

    @Override
    public Map<String, String> routerEnvironment(LlmServiceConfig config, RouterAccess access) {
        return Map.of("URL", access.baseUrl(), "TOKEN", access.token().reveal());
    }

    @Override
    public TypeId id() {
        return new TypeId("fake-router-client");
    }

    @Override
    public String displayName() {
        return "Fake router client";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of(), Map.of());
    }

    @Override
    public SettingsPage<LlmServiceConfig> settingsPage() {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        return List.of();
    }

    @Override
    public Set<ApiFlavor> apis() {
        return Set.of();
    }
}
