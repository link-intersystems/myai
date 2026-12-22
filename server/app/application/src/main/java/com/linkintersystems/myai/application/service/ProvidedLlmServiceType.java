package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.application.plugin.PluginPageContext;
import com.linkintersystems.myai.application.plugin.ServiceDirectory;
import com.linkintersystems.myai.application.plugin.ServiceTasks;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import java.util.Map;
import java.util.Objects;

record ProvidedLlmServiceType(LoadedPlugin plugin, LlmServiceType type) {

    ProvidedLlmServiceType {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(type, "type");
    }

    LlmServiceTypeId id() {
        return new LlmServiceTypeId(type.id().value());
    }

    PageContext pageContext(TemplateRenderingPort renderer) {
        return new PluginPageContext(plugin.resources(), renderer, ServiceDirectory.NONE);
    }

    PageContext pageContext(TemplateRenderingPort renderer, ServiceTasks tasks) {
        return new PluginPageContext(plugin.resources(), renderer, ServiceDirectory.NONE, tasks);
    }

    PageContext pageContext(TemplateRenderingPort renderer, ServiceTasks tasks, Map<String, Object> variables) {
        return new PluginPageContext(plugin.resources(), renderer, ServiceDirectory.NONE, tasks, variables);
    }
}
