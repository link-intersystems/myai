package com.linkintersystems.myai.plugins.ollama;

import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.Html;
import com.linkintersystems.myai.plugin.api.PageContext;
import com.linkintersystems.myai.plugin.api.RoutingTarget;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.TaskResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;

final class RecordingPageContext implements PageContext {

    private Map<String, Object> variables = Map.of();
    private final List<ContainerSpec> tasks = new ArrayList<>();
    private List<String> taskLines = List.of();
    private int taskExitCode;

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

    @Override
    public synchronized TaskResult runTask(ContainerSpec task, Predicate<String> logLines) {
        tasks.add(task);
        for (String line : taskLines) {
            if (!logLines.test(line)) {
                return new TaskResult(143, true);
            }
        }
        return new TaskResult(taskExitCode, false);
    }

    synchronized void answerTasks(int exitCode, List<String> lines) {
        taskExitCode = exitCode;
        taskLines = List.copyOf(lines);
    }

    synchronized List<ContainerSpec> tasks() {
        return List.copyOf(tasks);
    }

    Map<String, Object> variables() {
        return variables;
    }
}
