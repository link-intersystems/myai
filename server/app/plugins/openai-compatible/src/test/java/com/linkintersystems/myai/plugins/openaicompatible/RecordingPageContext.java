package com.linkintersystems.myai.plugins.openaicompatible;

import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.RoutingTarget;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

final class RecordingPageContext implements PageContext {

    private Map<String, Object> variables = Map.of();

    @Override
    public Html render(String template, Map<String, Object> variables) {
        this.variables = new TreeMap<>(variables);
        return new Html(template);
    }

    @Override
    public List<RoutingTarget> services() {
        return List.of();
    }

    @Override
    public List<String> modelsOf(String service) {
        return List.of();
    }

    @Override
    public Optional<ServiceConnection> connectionTo(String service) {
        return Optional.empty();
    }

    Map<String, Object> variables() {
        return variables;
    }
}
