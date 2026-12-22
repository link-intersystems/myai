package com.linkintersystems.myai.application.modelmanager;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.ModelReference;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.ReferencedServices;
import com.linkintersystems.myai.plugin.api.RoutingContext;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.plugin.api.RoutingStrategy;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.util.Map;
import java.util.Set;

final class FakeRoutingType implements RoutingStrategyType, ReferencedServices, SettingsPage<Settings> {

    @Override
    public TypeId id() {
        return new TypeId("fake-routing");
    }

    @Override
    public String displayName() {
        return "Fake routing";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of(), Map.of());
    }

    @Override
    public SettingsPage<Settings> settingsPage() {
        return this;
    }

    @Override
    public RoutingStrategy create(Settings settings, RoutingContext context) {
        return request -> new RoutingDecision.Reject(503, "fake");
    }

    @Override
    public Set<String> referencedServices(Settings settings) {
        return Set.of(settings.get("service").orElse(""));
    }

    @Override
    public Set<ModelReference> referencedModels(Settings settings) {
        return Set.of(new ModelReference(settings.get("service").orElse(""), settings.get("model").orElse("")));
    }

    @Override
    public Html render(Settings subject, PageContext context) {
        return new Html("");
    }

    @Override
    public SubmitResult submit(Settings subject, FormData form, PageContext context) {
        return new SubmitResult.Saved(subject);
    }
}
