package com.linkintersystems.myai.plugins.openaicompatible;

import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.PageContext;
import java.util.Map;
import java.util.TreeMap;

final class RecordingPageContext implements PageContext {

    private Map<String, Object> variables = Map.of();

    @Override
    public Html render(String template, Map<String, Object> variables) {
        this.variables = new TreeMap<>(variables);
        return new Html(template);
    }

    Map<String, Object> variables() {
        return variables;
    }
}
