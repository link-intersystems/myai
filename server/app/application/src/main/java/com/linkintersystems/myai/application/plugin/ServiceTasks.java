package com.linkintersystems.myai.application.plugin;

import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.TaskResult;
import java.util.function.Predicate;

public interface ServiceTasks {

    ServiceTasks NONE = (task, logLines) -> {
        throw new UnsupportedOperationException("Tasks run only from the panel of a running service");
    };

    TaskResult run(ContainerSpec task, Predicate<String> logLines);
}
