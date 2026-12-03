package com.linkintersystems.myai.plugins.payloadbased;

import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.plugins.routing.RouteEffort;
import com.linkintersystems.myai.plugins.routing.RouteTable;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class PayloadSettings {

    static final String CLASSIFIER_SERVICE = "classifier-service";
    static final String CLASSIFIER_MODEL = "classifier-model";
    static final String INSTRUCTIONS = "instructions";
    static final String DEFAULT_ROUTE = "default-route";
    static final String ROUTES = "routes";
    static final List<String> ROUTE_FIELDS = List.of("name", "criteria", "service", "model", RouteEffort.FIELD);

    private final Settings settings;

    PayloadSettings(Settings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    String value(String key) {
        return settings.get(key).orElse("");
    }

    String classifierService() {
        return value(CLASSIFIER_SERVICE);
    }

    String classifierModel() {
        return value(CLASSIFIER_MODEL);
    }

    String instructions() {
        return value(INSTRUCTIONS);
    }

    List<Map<String, String>> routes() {
        return new RouteTable().read(value(ROUTES));
    }

    Optional<Map<String, String>> route(String name) {
        return routes().stream().filter(route -> route.get("name").equals(name)).findFirst();
    }

    Map<String, String> defaultRoute() {
        return route(value(DEFAULT_ROUTE)).orElse(routes().getFirst());
    }
}
