package com.linkintersystems.myai.plugins.routing;

import com.linkintersystems.myai.plugin.api.RoutingTarget;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class RouteRows {

    private final List<String> fields;

    public RouteRows(List<String> fields) {
        this.fields = List.copyOf(Objects.requireNonNull(fields, "fields"));
    }

    public List<RouteRow> forPage(List<Map<String, String>> routes, List<RoutingTarget> services) {
        List<RouteRow> rows = new ArrayList<>();
        for (int index = 0; index < routes.size(); index++) {
            Map<String, String> route = routes.get(index);
            rows.add(new RouteRow(index, route, isBroken(route.getOrDefault("service", ""), services)));
        }
        Map<String, String> empty = new LinkedHashMap<>();
        fields.forEach(field -> empty.put(field, ""));
        rows.add(new RouteRow(routes.size(), empty, false));
        return rows;
    }

    public boolean isBroken(String service, List<RoutingTarget> services) {
        return !service.isEmpty() && services.stream().noneMatch(target -> target.id().equals(service));
    }
}
