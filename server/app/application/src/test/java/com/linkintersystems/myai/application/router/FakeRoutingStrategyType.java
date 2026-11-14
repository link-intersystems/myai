package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.InferenceRequest;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.RoutingContext;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.plugin.api.RoutingStrategy;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

final class FakeRoutingStrategyType implements RoutingStrategyType, SettingsPage<Settings> {

    private final List<InferenceRequest> requests = new ArrayList<>();
    private final List<RoutingContext> contexts = new ArrayList<>();
    private final List<Settings> settings = new ArrayList<>();
    private Function<InferenceRequest, RoutingDecision> decisions = request -> new RoutingDecision.Reject(400, "no decision");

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
        return new Settings(Map.of("level", "1"), Map.of());
    }

    @Override
    public SettingsPage<Settings> settingsPage() {
        return this;
    }

    @Override
    public Html render(Settings subject, PageContext context) {
        return new Html("level=" + subject.get("level").orElse("") + " services=" + context.services().size());
    }

    @Override
    public SubmitResult submit(Settings subject, FormData form, PageContext context) {
        String level = form.first("level").orElse("");
        if (form.first("test").isPresent()) {
            return new SubmitResult.Preview(new Html("tested " + level));
        }
        return level.matches("\\d+") ? new SubmitResult.Saved(subject.with("level", level))
                : new SubmitResult.Invalid(new Html("level must be a number"));
    }

    @Override
    public RoutingStrategy create(Settings settings, RoutingContext context) {
        contexts.add(context);
        this.settings.add(settings);
        return request -> {
            requests.add(request);
            return decisions.apply(request);
        };
    }

    void decide(Function<InferenceRequest, RoutingDecision> decisions) {
        this.decisions = decisions;
    }

    List<InferenceRequest> requests() {
        return requests;
    }

    Settings lastSettings() {
        return settings.getLast();
    }

    RoutingContext lastContext() {
        return contexts.getLast();
    }
}
