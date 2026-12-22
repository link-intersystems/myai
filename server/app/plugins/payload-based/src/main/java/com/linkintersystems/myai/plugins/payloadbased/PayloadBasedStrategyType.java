package com.linkintersystems.myai.plugins.payloadbased;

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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class PayloadBasedStrategyType implements RoutingStrategyType, SettingsPage<Settings>, ReferencedServices {

    private static final List<Map<String, String>> DEFAULT_ROUTES = List.of(
            Map.of("name", "fast", "service", "", "model", "", "criteria",
                    "Simple explanation, tiny isolated code change, formatting, straightforward test, lookup, or low-risk task."),
            Map.of("name", "coding", "service", "", "model", "", "criteria",
                    "Normal software implementation, development, refactoring, repository exploration, multi-file changes,"
                    + " tests, API changes, or ordinary debugging."),
            Map.of("name", "reasoning", "service", "", "model", "", "criteria",
                    "Difficult root-cause analysis, concurrency bug, deadlock, race condition, subtle performance issue,"
                    + " complex architecture decision, or difficult debugging requiring substantial reasoning."),
            Map.of("name", "large_context", "service", "", "model", "", "criteria",
                    "Task whose main difficulty is understanding a broad codebase spanning many files, modules, services,"
                    + " or a very large repository."));

    @Override
    public TypeId id() {
        return new TypeId("payload-based");
    }

    @Override
    public String displayName() {
        return "Payload-based";
    }

    @Override
    public Settings defaultSettings() {
        return new Settings(Map.of(PayloadSettings.CLASSIFIER_SERVICE, "", PayloadSettings.CLASSIFIER_MODEL, "tev1:4b",
                PayloadSettings.INSTRUCTIONS, "Choose the best model route for this software engineering request.",
                PayloadSettings.DEFAULT_ROUTE, "coding", PayloadSettings.ROUTES, new RouteTable().write(DEFAULT_ROUTES)), Map.of());
    }

    @Override
    public SettingsPage<Settings> settingsPage() {
        return this;
    }

    @Override
    public RoutingStrategy create(Settings settings, RoutingContext context) {
        return new PayloadRoutes(new PayloadSettings(settings), context);
    }

    @Override
    public Set<String> referencedServices(Settings settings) {
        PayloadSettings payload = new PayloadSettings(settings);
        return new RouteServices(payload.routes()).with(List.of(payload.classifierService()));
    }

    @Override
    public Set<ModelReference> referencedModels(Settings settings) {
        PayloadSettings payload = new PayloadSettings(settings);
        return new RouteServices(payload.routes())
                .models(List.of(new ModelReference(payload.classifierService(), payload.classifierModel())));
    }

    @Override
    public Html render(Settings subject, PageContext context) {
        return page(new PayloadSettings(subject), List.of(), null, "", context);
    }

    @Override
    public SubmitResult submit(Settings subject, FormData form, PageContext context) {
        List<Map<String, String>> routes = new FormRows("route-", PayloadSettings.ROUTE_FIELDS).rows(form);
        Settings changed = subject.with(PayloadSettings.ROUTES, new RouteTable().write(routes));
        for (String key : List.of(PayloadSettings.CLASSIFIER_SERVICE, PayloadSettings.CLASSIFIER_MODEL,
                PayloadSettings.INSTRUCTIONS, PayloadSettings.DEFAULT_ROUTE)) {
            changed = changed.with(key, form.first(key).orElse("").strip());
        }
        PayloadSettings settings = new PayloadSettings(changed);
        List<String> errors = errors(settings, routes, context);
        if (!errors.isEmpty()) {
            return new SubmitResult.Invalid(page(settings, errors, null, form.first("test-prompt").orElse(""), context));
        }
        if (form.first("test").isPresent()) {
            String prompt = form.first("test-prompt").orElse("");
            return new SubmitResult.Preview(page(settings, List.of(), tested(settings, prompt, context), prompt, context));
        }
        return new SubmitResult.Saved(changed);
    }

    private Map<String, Object> tested(PayloadSettings settings, String prompt, PageContext context) {
        Map<String, Object> result = new LinkedHashMap<>();
        try {
            Classification classification = context.connectionTo(settings.classifierService())
                    .map(connection -> new RouterModel(connection, settings.classifierModel(), settings.instructions()))
                    .orElseThrow(() -> new IllegalStateException("The router model's service is not reachable"))
                    .classify(prompt, settings.routes());
            result.put("route", classification.route());
            result.put("probabilities", classification.probabilities());
            result.put("confidence", classification.confidence());
        } catch (RuntimeException e) {
            result.put("error", e.getMessage());
        }
        return result;
    }

    private List<String> errors(PayloadSettings settings, List<Map<String, String>> routes, PageContext context) {
        List<String> errors = new ArrayList<>();
        Set<String> names = new HashSet<>();
        if (routes.isEmpty()) {
            errors.add("Add at least one route");
        }
        for (Map<String, String> route : routes) {
            String name = route.get("name");
            if (!name.matches("[A-Za-z0-9_-]+")) {
                errors.add("A route needs a name of letters, digits, - and _: " + name);
            } else if (!names.add(name)) {
                errors.add("Two routes are named " + name);
            }
            if (route.get("criteria").isEmpty()) {
                errors.add("The route " + name + " needs criteria for the router model");
            }
            if (!new RouteEffort().isValid(route.get(RouteEffort.FIELD))) {
                errors.add("The route " + name + " has an unknown effort: " + route.get(RouteEffort.FIELD));
            }
        }
        if (!routes.isEmpty() && settings.route(settings.value(PayloadSettings.DEFAULT_ROUTE)).isEmpty()) {
            errors.add("The default route must be one of the routes");
        }
        if (routes.size() > 1 && settings.classifierService().isEmpty()) {
            errors.add("Choose the service of the router model");
        }
        return errors;
    }

    private Html page(PayloadSettings settings, List<String> errors, Map<String, Object> test, String prompt,
            PageContext context) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("routes", new RouteRows(PayloadSettings.ROUTE_FIELDS).forPage(settings.routes(), context.services()));
        variables.put("services", context.services());
        variables.put("efforts", new RouteEffort().choices());
        variables.put("classifierService", settings.classifierService());
        variables.put("classifierModel", settings.classifierModel());
        variables.put("classifierModels", settings.classifierService().isEmpty() ? List.of() : context.modelsOf(settings.classifierService()));
        variables.put("classifierBroken", new RouteRows(List.of()).isBroken(settings.classifierService(), context.services()));
        variables.put("instructions", settings.instructions());
        variables.put("defaultRoute", settings.value(PayloadSettings.DEFAULT_ROUTE));
        variables.put("errors", errors);
        variables.put("test", test);
        variables.put("prompt", prompt);
        return context.render("settings", variables);
    }
}
