package com.linkintersystems.myai.boot.testplugin;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class GreetingServiceType implements ManagedLlmServiceType, SettingsPage<LlmServiceConfig> {

    @Override
    public TypeId id() {
        return new TypeId("greeting");
    }

    @Override
    public String displayName() {
        return "Greeting";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of("greeting", "Hello"), Map.of());
    }

    @Override
    public SettingsPage<LlmServiceConfig> settingsPage() {
        return this;
    }

    @Override
    public Html render(LlmServiceConfig subject, PageContext context) {
        return page(subject.settings().get("greeting").orElse(""), subject, context, null);
    }

    @Override
    public SubmitResult submit(LlmServiceConfig subject, FormData form, PageContext context) {
        String greeting = form.first("greeting").orElse("").strip();
        if (greeting.isEmpty()) {
            return new SubmitResult.Invalid(page(greeting, subject, context, "A greeting is required"));
        }
        Settings settings = subject.settings().with("greeting", greeting);
        String token = form.first("token").orElse("");
        return new SubmitResult.Saved(token.isEmpty() ? settings : settings.withSecret("token", new Secret(token)));
    }

    @Override
    public ContainerSpec containerSpec(LlmServiceConfig config) {
        return new ContainerSpec.Builder("greeting/llm:1", 8000)
                .environment("GREETING", config.settings().get("greeting").orElse(""))
                .build();
    }

    private Html page(String greeting, LlmServiceConfig subject, PageContext context, String error) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("greeting", greeting);
        variables.put("tokenSet", subject.settings().secret("token").isPresent());
        variables.put("devices", subject.devices().size());
        variables.put("error", error);
        return context.render("settings", variables);
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        return List.of("fake-model");
    }

    @Override
    public Set<ApiFlavor> apis() {
        return Set.of(ApiFlavor.ANTHROPIC, ApiFlavor.OPENAI);
    }
}
