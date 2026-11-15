package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.plugin.api.ActionResult;
import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.ExternalLlmServiceType;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.ServicePanel;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class FakeExternalLlmServiceType implements ExternalLlmServiceType, SettingsPage<LlmServiceConfig>, ServicePanel {

    @Override
    public TypeId id() {
        return new TypeId("fake-external");
    }

    @Override
    public String displayName() {
        return "Fake external";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of("url", "https://ai.example/strata"), Map.of());
    }

    @Override
    public SettingsPage<LlmServiceConfig> settingsPage() {
        return this;
    }

    @Override
    public Html render(LlmServiceConfig subject, PageContext context) {
        return new Html("url=" + subject.settings().get("url").orElse(""));
    }

    @Override
    public SubmitResult submit(LlmServiceConfig subject, FormData form, PageContext context) {
        return new SubmitResult.Saved(subject.settings());
    }

    @Override
    public URI endpoint(LlmServiceConfig config) {
        return URI.create(config.settings().get("url").orElseThrow());
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        return List.of();
    }

    @Override
    public Html renderPanel(LlmServiceConfig config, ServiceConnection connection, PageContext context) {
        return new Html("models: " + connection.get("/v1/models").body());
    }

    @Override
    public ActionResult act(LlmServiceConfig config, String action, FormData form, ServiceConnection connection,
            PageContext context) {
        return new ActionResult(false, "none");
    }

    @Override
    public Set<ApiFlavor> apis() {
        return Set.of(ApiFlavor.OPENAI);
    }
}
