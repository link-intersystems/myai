package com.linkintersystems.myai.plugins.openaicompatible;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.linkintersystems.myai.plugin.api.ActionResult;
import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.BearerAuthenticated;
import com.linkintersystems.myai.plugin.api.ExternalLlmServiceType;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.HttpResult;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.ServicePanel;
import com.linkintersystems.myai.plugin.api.ServiceUnavailableException;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class OpenAiCompatibleServiceType implements ExternalLlmServiceType, SettingsPage<LlmServiceConfig>, ServicePanel,
        BearerAuthenticated {

    private static final String URL = "url";
    private static final String TOKEN = "token";

    @Override
    public TypeId id() {
        return new TypeId("openai-compatible");
    }

    @Override
    public String displayName() {
        return "OpenAI-compatible (external)";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of(URL, "http://localhost:8080"), Map.of());
    }

    @Override
    public SettingsPage<LlmServiceConfig> settingsPage() {
        return this;
    }

    @Override
    public Html render(LlmServiceConfig subject, PageContext context) {
        return page(subject.settings().get(URL).orElse(""), subject.settings(), null, context);
    }

    @Override
    public SubmitResult submit(LlmServiceConfig subject, FormData form, PageContext context) {
        String url = form.first(URL).orElse("").strip();
        Optional<URI> endpoint = new EndpointUrl().parse(url);
        if (endpoint.isEmpty()) {
            return new SubmitResult.Invalid(page(url, subject.settings(),
                    "The URL must be http(s)://host[:port][/path], without user, query or fragment", context));
        }
        Settings settings = subject.settings().with(URL, endpoint.get().toString());
        String token = form.first(TOKEN).orElse("").strip();
        if (form.first("remove-token").isPresent()) {
            settings = settings.without(TOKEN);
        } else if (!token.isEmpty()) {
            settings = settings.withSecret(TOKEN, new Secret(token));
        }
        return new SubmitResult.Saved(settings);
    }

    @Override
    public URI endpoint(LlmServiceConfig config) {
        return new EndpointUrl().parse(config.settings().get(URL).orElse(""))
                .orElseThrow(() -> new IllegalStateException("No valid URL for " + config.name()));
    }

    @Override
    public Optional<String> bearerToken(LlmServiceConfig config) {
        return config.settings().secret(TOKEN).map(Secret::reveal);
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        HttpResult result = connection.get("/v1/models");
        if (!result.isSuccess()) {
            throw new IllegalStateException("The service answered " + result.status());
        }
        try {
            List<String> models = new ArrayList<>();
            new ObjectMapper().readTree(result.body()).path("data").forEach(model -> models.add(model.path("id").asText()));
            return models;
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("The service sent no JSON model list", e);
        }
    }

    @Override
    public Html renderPanel(LlmServiceConfig config, ServiceConnection connection, PageContext context) {
        Map<String, Object> variables = new HashMap<>();
        try {
            variables.put("models", availableModels(config, connection));
        } catch (IllegalStateException | ServiceUnavailableException e) {
            variables.put("error", e.getMessage());
        }
        variables.put("endpoint", endpoint(config).toString());
        return context.render("panel", variables);
    }

    @Override
    public Optional<Html> renderSummary(LlmServiceConfig config, ServiceConnection connection, PageContext context) {
        return Optional.of(renderPanel(config, connection, context));
    }

    @Override
    public ActionResult act(LlmServiceConfig config, String action, FormData form, ServiceConnection connection,
            PageContext context) {
        return new ActionResult(false, "No action " + action);
    }

    private Html page(String url, Settings settings, String error, PageContext context) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("url", url);
        variables.put("tokenSet", settings.secret(TOKEN).isPresent());
        variables.put("error", error);
        return context.render("settings", variables);
    }

    @Override
    public Set<ApiFlavor> apis() {
        return Set.of(ApiFlavor.OPENAI);
    }
}
