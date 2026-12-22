package com.linkintersystems.myai.plugins.passthrough;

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
import com.linkintersystems.myai.plugins.routing.RouteRows;
import com.linkintersystems.myai.plugins.routing.RouteServices;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class PassthroughStrategyType implements RoutingStrategyType, SettingsPage<Settings>, ReferencedServices {

    private static final String SERVICE = "service";
    private static final String MODEL = "model";

    @Override
    public TypeId id() {
        return new TypeId("passthrough");
    }

    @Override
    public String displayName() {
        return "Passthrough";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of(SERVICE, "", MODEL, ""), Map.of());
    }

    @Override
    public SettingsPage<Settings> settingsPage() {
        return this;
    }

    @Override
    public RoutingStrategy create(Settings settings, RoutingContext context) {
        String service = settings.get(SERVICE).orElse("");
        Optional<String> model = settings.get(MODEL).filter(value -> !value.isBlank());
        return request -> service.isEmpty()
                ? new RoutingDecision.Reject(503, "Passthrough has no service: choose one on the routing page")
                : new RoutingDecision.ForwardUnchanged(service, model);
    }

    @Override
    public Set<String> referencedServices(Settings settings) {
        return new RouteServices(List.of()).with(List.of(settings.get(SERVICE).orElse("")));
    }

    @Override
    public Set<ModelReference> referencedModels(Settings settings) {
        return new RouteServices(List.of())
                .models(List.of(new ModelReference(settings.get(SERVICE).orElse(""), settings.get(MODEL).orElse(""))));
    }

    @Override
    public Html render(Settings subject, PageContext context) {
        return page(subject, null, context);
    }

    @Override
    public SubmitResult submit(Settings subject, FormData form, PageContext context) {
        String service = form.first(SERVICE).orElse("").strip();
        Settings settings = subject.with(SERVICE, service).with(MODEL, form.first(MODEL).orElse("").strip());
        if (context.services().stream().noneMatch(target -> target.id().equals(service))) {
            return new SubmitResult.Invalid(page(settings, "Choose a service", context));
        }
        return new SubmitResult.Saved(settings);
    }

    private Html page(Settings settings, String error, PageContext context) {
        String service = settings.get(SERVICE).orElse("");
        Map<String, Object> variables = new HashMap<>();
        variables.put("services", context.services());
        variables.put("service", service);
        variables.put("model", settings.get(MODEL).orElse(""));
        variables.put("models", service.isEmpty() ? List.of() : context.modelsOf(service));
        variables.put("broken", new RouteRows(List.of()).isBroken(service, context.services()));
        variables.put("error", error);
        return context.render("settings", variables);
    }
}
