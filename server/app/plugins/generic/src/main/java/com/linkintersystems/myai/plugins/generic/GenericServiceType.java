package com.linkintersystems.myai.plugins.generic;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.ImageVersioning;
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
import java.util.List;
import java.util.Map;
import java.util.Set;

final class GenericServiceType implements ManagedLlmServiceType, ImageVersioning, SettingsPage<LlmServiceConfig>, WebInterfaces {

    private static final String MODELS_PATH = "/v1/models";

    @Override
    public TypeId id() {
        return new TypeId("generic");
    }

    @Override
    public String displayName() {
        return "Generic container";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of(GenericSettings.PORT, GenericSettings.DEFAULT_PORT), Map.of());
    }

    @Override
    public SettingsPage<LlmServiceConfig> settingsPage() {
        return this;
    }

    @Override
    public Html render(LlmServiceConfig subject, PageContext context) {
        return page(subject.settings(), List.of(), context);
    }

    @Override
    public SubmitResult submit(LlmServiceConfig subject, FormData form, PageContext context) {
        GenericSettingsForm.Validated validated = new GenericSettingsForm(subject.settings()).parse(form);
        if (!validated.isValid()) {
            return new SubmitResult.Invalid(page(validated.settings(), validated.errors(), context));
        }
        return new SubmitResult.Saved(validated.settings());
    }

    @Override
    public ContainerSpec containerSpec(LlmServiceConfig config) {
        GenericSettings settings = new GenericSettings(config.settings());
        ContainerSpec.Builder spec = new ContainerSpec.Builder(settings.image(), settings.port())
                .entrypoint(settings.entrypoint())
                .command(settings.command());
        settings.environment().forEach(spec::environment);
        settings.secretEnvironment().revealed().forEach(spec::environment);
        settings.volumes().forEach(spec::volume);
        config.devices().forEach(device -> device.deviceNodes().forEach(spec::deviceNode));
        return spec.build();
    }

    @Override
    public Settings withImage(Settings settings, String image) {
        return settings.with(GenericSettings.IMAGE, image);
    }

    @Override
    public List<WebInterfaceDefinition> webInterfaces() {
        return List.of();
    }

    @Override
    public List<WebInterfaceDefinition> webInterfaces(LlmServiceConfig config) {
        return new GenericSettings(config.settings()).webInterfaces();
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        if (apis(config).isEmpty()) {
            return List.of();
        }
        return new ModelList(connection.get(MODELS_PATH)).models();
    }

    @Override
    public Set<ApiFlavor> apis() {
        return Set.of();
    }

    @Override
    public Set<ApiFlavor> apis(LlmServiceConfig config) {
        return new GenericSettings(config.settings()).apis();
    }

    private Html page(Settings stored, List<String> errors, PageContext context) {
        GenericSettings settings = new GenericSettings(stored);
        Set<ApiFlavor> apis = settings.apis();
        return context.render("settings", Map.ofEntries(
                Map.entry("image", settings.image()),
                Map.entry("entrypoint", settings.text(GenericSettings.ENTRYPOINT)),
                Map.entry("command", settings.text(GenericSettings.COMMAND)),
                Map.entry("environment", settings.text(GenericSettings.ENVIRONMENT)),
                Map.entry("secretEnvironment", String.join("\n", settings.secretEnvironment().names())),
                Map.entry("volumes", settings.text(GenericSettings.VOLUMES)),
                Map.entry("port", settings.text(GenericSettings.PORT)),
                Map.entry("openAi", apis.contains(ApiFlavor.OPENAI)),
                Map.entry("anthropic", apis.contains(ApiFlavor.ANTHROPIC)),
                Map.entry("webInterfaces", settings.text(GenericSettings.WEB_INTERFACES)),
                Map.entry("errors", errors)));
    }
}
