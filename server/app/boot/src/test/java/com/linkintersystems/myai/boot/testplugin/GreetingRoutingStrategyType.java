package com.linkintersystems.myai.boot.testplugin;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.RequestKind;
import com.linkintersystems.myai.plugin.api.RoutingContext;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.plugin.api.RoutingStrategy;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.plugin.api.RoutingTarget;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import java.util.List;
import java.util.Map;

public final class GreetingRoutingStrategyType implements RoutingStrategyType, SettingsPage<Settings> {

    @Override
    public TypeId id() {
        return new TypeId("greeting-routing");
    }

    @Override
    public String displayName() {
        return "Greeting routing";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of("model", "greeted"), Map.of());
    }

    @Override
    public SettingsPage<Settings> settingsPage() {
        return this;
    }

    @Override
    public Html render(Settings subject, PageContext context) {
        return new Html("<input name=\"model\" value=\"" + subject.get("model").orElse("") + "\">");
    }

    @Override
    public SubmitResult submit(Settings subject, FormData form, PageContext context) {
        return new SubmitResult.Saved(subject.with("model", form.first("model").orElse("greeted")));
    }

    @Override
    public RoutingStrategy create(Settings settings, RoutingContext context) {
        String model = settings.get("model").orElse("greeted");
        return request -> {
            if (request.kind() == RequestKind.MODELS) {
                return new RoutingDecision.ListModels(List.of(model));
            }
            return context.services().stream().filter(RoutingTarget::reachable).findFirst()
                    .<RoutingDecision>map(target -> new RoutingDecision.RouteTo(target.id(), model))
                    .orElseGet(() -> new RoutingDecision.Reject(503, "No service is reachable"));
        };
    }
}
