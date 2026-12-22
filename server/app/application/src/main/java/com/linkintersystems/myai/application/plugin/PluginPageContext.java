package com.linkintersystems.myai.application.plugin;

import com.linkintersystems.myai.domain.plugin.PluginResourcePath;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.RoutingTarget;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.TaskResult;
import com.linkintersystems.myai.port.out.plugin.PluginResources;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public final class PluginPageContext implements PageContext {

    private static final String TEMPLATE_DIRECTORY = "templates";
    private static final String TEMPLATE_SUFFIX = ".html";

    private final PluginResources resources;
    private final TemplateRenderingPort renderer;
    private final ServiceDirectory directory;
    private final ServiceTasks tasks;
    private final Map<String, Object> pageVariables;

    public PluginPageContext(PluginResources resources, TemplateRenderingPort renderer, ServiceDirectory directory) {
        this(resources, renderer, directory, ServiceTasks.NONE);
    }

    public PluginPageContext(PluginResources resources, TemplateRenderingPort renderer, ServiceDirectory directory,
            ServiceTasks tasks) {
        this(resources, renderer, directory, tasks, Map.of());
    }

    public PluginPageContext(PluginResources resources, TemplateRenderingPort renderer, ServiceDirectory directory,
            ServiceTasks tasks, Map<String, Object> pageVariables) {
        this.resources = Objects.requireNonNull(resources, "resources");
        this.renderer = Objects.requireNonNull(renderer, "renderer");
        this.directory = Objects.requireNonNull(directory, "directory");
        this.tasks = Objects.requireNonNull(tasks, "tasks");
        this.pageVariables = Map.copyOf(Objects.requireNonNull(pageVariables, "pageVariables"));
    }

    @Override
    public List<RoutingTarget> services() {
        return directory.services();
    }

    @Override
    public List<String> modelsOf(String service) {
        return directory.modelsOf(service);
    }

    @Override
    public Optional<ServiceConnection> connectionTo(String service) {
        return directory.connectionTo(service);
    }

    @Override
    public TaskResult runTask(ContainerSpec task, Predicate<String> logLines) {
        return tasks.run(task, logLines);
    }

    @Override
    public Html render(String template, Map<String, Object> variables) {
        Objects.requireNonNull(template, "template");
        Objects.requireNonNull(variables, "variables");
        Map<String, Object> all = new LinkedHashMap<>(pageVariables);
        all.putAll(variables);
        return new Html(renderer.render(templateSource(template), all));
    }

    private String templateSource(String template) {
        PluginResourcePath path = new PluginResourcePath(template + TEMPLATE_SUFFIX).under(TEMPLATE_DIRECTORY);
        byte[] source = resources.read(path)
                .orElseThrow(() -> new IllegalArgumentException("Plugin template not found: " + path));
        return new String(source, StandardCharsets.UTF_8);
    }
}
