package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.application.service.ServiceEndpoints;
import com.linkintersystems.myai.plugin.api.RoutingContext;
import com.linkintersystems.myai.plugin.api.RoutingTarget;
import java.util.List;
import java.util.Objects;

final class ServiceRoutingContext implements RoutingContext {

    private final ServiceEndpoints endpoints;

    ServiceRoutingContext(ServiceEndpoints endpoints) {
        this.endpoints = Objects.requireNonNull(endpoints, "endpoints");
    }

    @Override
    public List<RoutingTarget> services() {
        return endpoints.services().stream()
                .map(service -> new RoutingTarget(service.id(), service.name(), service.type(), service.reachable()))
                .toList();
    }
}
