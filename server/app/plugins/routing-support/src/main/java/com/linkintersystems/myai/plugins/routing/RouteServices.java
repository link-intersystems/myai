package com.linkintersystems.myai.plugins.routing;

import com.linkintersystems.myai.plugin.api.ModelReference;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class RouteServices {

    private final List<Map<String, String>> routes;

    public RouteServices(List<Map<String, String>> routes) {
        this.routes = List.copyOf(Objects.requireNonNull(routes, "routes"));
    }

    public Set<String> with(List<String> otherServices) {
        Objects.requireNonNull(otherServices, "otherServices");
        Stream<String> routeServices = routes.stream().map(route -> route.getOrDefault("service", ""));
        Set<String> services = new LinkedHashSet<>();
        Stream.concat(routeServices, otherServices.stream()).map(String::strip).filter(service -> !service.isEmpty())
                .forEach(services::add);
        return Set.copyOf(services);
    }

    public Set<ModelReference> models(List<ModelReference> otherModels) {
        Objects.requireNonNull(otherModels, "otherModels");
        Stream<ModelReference> routeModels = routes.stream()
                .map(route -> new ModelReference(route.getOrDefault("service", ""), route.getOrDefault("model", "")));
        return Stream.concat(routeModels, otherModels.stream())
                .map(reference -> new ModelReference(reference.service().strip(), reference.model().strip()))
                .filter(reference -> !reference.service().isEmpty() && !reference.model().isEmpty())
                .collect(Collectors.toUnmodifiableSet());
    }
}
