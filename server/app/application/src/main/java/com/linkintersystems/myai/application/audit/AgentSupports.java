package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.plugin.api.AgentPlugin;
import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class AgentSupports {

    private final PluginRegistry plugins;

    public AgentSupports(PluginRegistry plugins) {
        this.plugins = Objects.requireNonNull(plugins, "plugins");
    }

    AgentSupport of(AgentRequest request) {
        Objects.requireNonNull(request, "request");
        return all().stream()
                .filter(support -> recognizes(support, request))
                .findFirst()
                .orElse(UnrecognizedAgent.INSTANCE);
    }

    Optional<AgentSupport> find(String id) {
        Objects.requireNonNull(id, "id");
        return all().stream().filter(support -> support.id().value().equals(id)).findFirst();
    }

    String displayName(String id) {
        return find(id).map(AgentSupport::displayName).orElse(id);
    }

    private List<AgentSupport> all() {
        return plugins.all().stream()
                .flatMap(plugin -> plugin.as(AgentPlugin.class).stream())
                .flatMap(plugin -> plugin.agentSupports().stream())
                .sorted(Comparator.comparing(AgentSupport::fallback))
                .toList();
    }

    private boolean recognizes(AgentSupport support, AgentRequest request) {
        try {
            return support.recognizes(request);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
