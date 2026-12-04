package com.linkintersystems.myai.plugin.api;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;

public interface PageContext {

    Html render(String template, Map<String, Object> variables);

    List<RoutingTarget> services();

    List<String> modelsOf(String service);

    Optional<ServiceConnection> connectionTo(String service);

    default TaskResult runTask(ContainerSpec task, Predicate<String> logLines) {
        throw new UnsupportedOperationException("Tasks run only from the panel of a running service");
    }
}
