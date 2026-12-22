package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.plugin.api.ModelReference;
import com.linkintersystems.myai.plugin.api.ReferencedServices;
import com.linkintersystems.myai.plugin.api.RoutingPlugin;
import com.linkintersystems.myai.plugin.api.Settings;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class RoutingStrategyTypes {

    private final PluginRegistry plugins;

    public RoutingStrategyTypes(PluginRegistry plugins) {
        this.plugins = Objects.requireNonNull(plugins, "plugins");
    }

    public Set<String> referencedServices(RoutingStrategyConfig strategy) {
        Objects.requireNonNull(strategy, "strategy");
        return find(strategy.type()).map(ProvidedRoutingStrategyType::type)
                .filter(ReferencedServices.class::isInstance).map(ReferencedServices.class::cast)
                .map(references -> reportedBy(references, strategy))
                .orElse(Set.of());
    }

    public Set<ModelReference> referencedModels(RoutingStrategyConfig strategy) {
        Objects.requireNonNull(strategy, "strategy");
        return find(strategy.type()).map(ProvidedRoutingStrategyType::type)
                .filter(ReferencedServices.class::isInstance).map(ReferencedServices.class::cast)
                .map(references -> modelsReportedBy(references, strategy))
                .orElse(Set.of());
    }

    private Set<ModelReference> modelsReportedBy(ReferencedServices references, RoutingStrategyConfig strategy) {
        try {
            return references.referencedModels(new Settings(strategy.settings(), Map.of()));
        } catch (RuntimeException e) {
            return Set.of();
        }
    }

    private Set<String> reportedBy(ReferencedServices references, RoutingStrategyConfig strategy) {
        try {
            return references.referencedServices(new Settings(strategy.settings(), Map.of()));
        } catch (RuntimeException e) {
            return Set.of();
        }
    }

    List<ProvidedRoutingStrategyType> all() {
        return plugins.all().stream()
                .flatMap(plugin -> plugin.as(RoutingPlugin.class).stream()
                        .flatMap(kind -> kind.routingStrategyTypes().stream())
                        .map(type -> new ProvidedRoutingStrategyType(plugin, type)))
                .toList();
    }

    Optional<ProvidedRoutingStrategyType> find(RoutingStrategyTypeId id) {
        return all().stream().filter(type -> type.id().equals(id)).findFirst();
    }

    ProvidedRoutingStrategyType require(RoutingStrategyTypeId id) {
        return find(Objects.requireNonNull(id, "id"))
                .orElseThrow(() -> new IllegalArgumentException("No plugin provides the routing strategy type " + id));
    }
}
