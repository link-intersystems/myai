package com.linkintersystems.myai.plugins.modelbased;

import com.linkintersystems.myai.plugin.api.FormData;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.ModelReference;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.ReferencedServices;
import com.linkintersystems.myai.plugin.api.RoutingContext;
import com.linkintersystems.myai.plugin.api.RoutingStrategy;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugin.api.SettingsPage;
import com.linkintersystems.myai.plugin.api.SubmitResult;
import com.linkintersystems.myai.plugin.api.TypeId;
import com.linkintersystems.myai.plugins.routing.FormRows;
import com.linkintersystems.myai.plugins.routing.RouteEffort;
import com.linkintersystems.myai.plugins.routing.RouteRows;
import com.linkintersystems.myai.plugins.routing.RouteServices;
import com.linkintersystems.myai.plugins.routing.RouteTable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ModelBasedStrategyType implements RoutingStrategyType, SettingsPage<Settings>, ReferencedServices {

    private static final String ROUTES = "routes";
    private static final String DEFAULT_SERVICE = "default-service";
    private static final String DEFAULT_MODEL = "default-model";
    private static final String DEFAULT_EFFORT = "default-effort";
    private static final List<String> FIELDS = List.of("name", "service", "model", RouteEffort.FIELD);

    @Override
    public TypeId id() {
        return new TypeId("model-based");
    }

    @Override
    public String displayName() {
        return "Model-based";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of(ROUTES, "[]", DEFAULT_SERVICE, "", DEFAULT_MODEL, "", DEFAULT_EFFORT, ""), Map.of());
    }

    @Override
    public SettingsPage<Settings> settingsPage() {
        return this;
    }

    @Override
    public RoutingStrategy create(Settings settings, RoutingContext context) {
        Map<String, String> defaultRoute = Map.of("service", settings.get(DEFAULT_SERVICE).orElse(""),
                "model", settings.get(DEFAULT_MODEL).orElse(""), RouteEffort.FIELD, settings.get(DEFAULT_EFFORT).orElse(""));
        return new ModelRoutes(new RouteTable().read(settings.get(ROUTES).orElse("")), defaultRoute);
    }

    @Override
    public Set<String> referencedServices(Settings settings) {
        return new RouteServices(new RouteTable().read(settings.get(ROUTES).orElse("")))
                .with(List.of(settings.get(DEFAULT_SERVICE).orElse("")));
    }

    @Override
    public Set<ModelReference> referencedModels(Settings settings) {
        return new RouteServices(new RouteTable().read(settings.get(ROUTES).orElse(""))).models(List.of(
                new ModelReference(settings.get(DEFAULT_SERVICE).orElse(""), settings.get(DEFAULT_MODEL).orElse(""))));
    }

    @Override
    public Html render(Settings subject, PageContext context) {
        return page(subject, new RouteTable().read(subject.get(ROUTES).orElse("")), List.of(), context);
    }

    @Override
    public SubmitResult submit(Settings subject, FormData form, PageContext context) {
        List<Map<String, String>> routes = new FormRows("route-", FIELDS).rows(form);
        Settings settings = subject.with(ROUTES, new RouteTable().write(routes))
                .with(DEFAULT_SERVICE, form.first(DEFAULT_SERVICE).orElse("").strip())
                .with(DEFAULT_MODEL, form.first(DEFAULT_MODEL).orElse("").strip())
                .with(DEFAULT_EFFORT, form.first(DEFAULT_EFFORT).orElse("").strip());
        List<String> errors = errors(routes, settings, context);
        return errors.isEmpty() ? new SubmitResult.Saved(settings) : new SubmitResult.Invalid(page(settings, routes, errors, context));
    }

    private List<String> errors(List<Map<String, String>> routes, Settings settings, PageContext context) {
        List<String> errors = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (Map<String, String> route : routes) {
            String name = route.get("name");
            if (!name.matches("[A-Za-z0-9._:/-]+")) {
                errors.add("A route needs a model name without spaces: " + name);
            } else if (!names.add(name)) {
                errors.add("Two routes are named " + name);
            }
            if (route.get("service").isEmpty()) {
                errors.add("The route " + name + " needs a service");
            }
            if (!new RouteEffort().isValid(route.get(RouteEffort.FIELD))) {
                errors.add("The route " + name + " has an unknown effort: " + route.get(RouteEffort.FIELD));
            }
        }
        if (settings.get(DEFAULT_SERVICE).orElse("").isEmpty() && !settings.get(DEFAULT_MODEL).orElse("").isEmpty()) {
            errors.add("The default route needs a service for its model");
        }
        if (!new RouteEffort().isValid(settings.get(DEFAULT_EFFORT).orElse(""))) {
            errors.add("The default route has an unknown effort: " + settings.get(DEFAULT_EFFORT).orElse(""));
        }
        return errors;
    }

    private Html page(Settings settings, List<Map<String, String>> routes, List<String> errors, PageContext context) {
        String defaultService = settings.get(DEFAULT_SERVICE).orElse("");
        Map<String, Object> variables = new HashMap<>();
        variables.put("routes", new RouteRows(FIELDS).forPage(routes, context.services()));
        variables.put("services", context.services());
        variables.put("defaultService", defaultService);
        variables.put("defaultModel", settings.get(DEFAULT_MODEL).orElse(""));
        variables.put("defaultEffort", settings.get(DEFAULT_EFFORT).orElse(""));
        variables.put("efforts", new RouteEffort().choices());
        variables.put("defaultBroken", new RouteRows(FIELDS).isBroken(defaultService, context.services()));
        variables.put("models", modelsByService(context));
        variables.put("errors", errors);
        return context.render("settings", variables);
    }

    private Map<String, List<String>> modelsByService(PageContext context) {
        Map<String, List<String>> models = new HashMap<>();
        context.services().forEach(service -> models.put(service.id(), context.modelsOf(service.id())));
        return models;
    }
}
