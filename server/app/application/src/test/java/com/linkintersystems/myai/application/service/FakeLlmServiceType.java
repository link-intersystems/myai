package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.util.Map;

final class FakeLlmServiceType implements LlmServiceType, SettingsPage<LlmServiceConfig> {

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
        Settings settings = subject.settings().with("context", contextSize);
        String token = form.first("token").orElse("");
        return new SubmitResult.Saved(token.isEmpty() ? settings : settings.withSecret("token", new Secret(token)));
    }
}
