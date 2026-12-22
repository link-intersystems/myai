package com.linkintersystems.myai.application.modelmanager;

import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.CommandSite;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.ContainerVolume;
import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.InstalledModel;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.ModelManagement;
import com.linkintersystems.myai.plugin.api.ModelProgress;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class FakeModelManagedType implements ManagedLlmServiceType, ModelManagement, SettingsPage<LlmServiceConfig> {

    static final String STORAGE = "/models";

    @Override
    public TypeId id() {
        return new TypeId("fake-models");
    }

    @Override
    public String displayName() {
        return "Fake models";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of(), Map.of());
    }

    @Override
    public SettingsPage<LlmServiceConfig> settingsPage() {
        return this;
    }

    @Override
    public List<String> availableModels(LlmServiceConfig config, ServiceConnection connection) {
        return List.of();
    }

    @Override
    public Set<ApiFlavor> apis() {
        return Set.of(ApiFlavor.OPENAI);
    }

    @Override
    public ContainerSpec containerSpec(LlmServiceConfig config) {
        return new ContainerSpec.Builder("fake/models:1", 8000).command(List.of("serve"))
                .deviceNode("/dev/dri/renderD128").group("44").environment("TOKEN", "t")
                .volume(new ContainerVolume("models", STORAGE, false)).build();
    }

    @Override
    public String storagePath() {
        return STORAGE;
    }

    @Override
    public List<String> listCommand(LlmServiceConfig config, CommandSite site) {
        return List.of("list");
    }

    @Override
    public List<InstalledModel> installedModels(String listOutput) {
        return listOutput.lines().map(line -> line.split(" "))
                .map(fields -> new InstalledModel(fields[0], Long.parseLong(fields[1]), Boolean.parseBoolean(fields[2])))
                .toList();
    }

    @Override
    public List<String> installCommand(LlmServiceConfig config, CommandSite site, String model) {
        return List.of("install", model);
    }

    @Override
    public Optional<ModelProgress> installProgress(String line) {
        return line.startsWith("progress ") ? Optional.of(new ModelProgress(Double.parseDouble(line.substring(9)), "downloading"))
                : Optional.empty();
    }

    @Override
    public List<String> removeCommand(LlmServiceConfig config, CommandSite site, String model) {
        return List.of("remove", model);
    }

    @Override
    public Optional<String> invalidModelName(String model) {
        return model.contains(" ") || model.isEmpty() ? Optional.of("A model name has no spaces") : Optional.empty();
    }

    @Override
    public List<String> suggestedModels(LlmServiceConfig config) {
        return Arrays.asList("small", "large");
    }

    @Override
    public Optional<String> selectedModel(LlmServiceConfig config) {
        return config.settings().get("model");
    }

    @Override
    public Html render(LlmServiceConfig subject, PageContext context) {
        return new Html("");
    }

    @Override
    public SubmitResult submit(LlmServiceConfig subject, FormData form, PageContext context) {
        return new SubmitResult.Saved(subject.settings());
    }
}
