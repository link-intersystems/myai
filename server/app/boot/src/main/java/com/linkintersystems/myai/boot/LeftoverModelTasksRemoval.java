package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.application.modelmanager.LeftoverModelTasks;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;

final class LeftoverModelTasksRemoval implements SmartInitializingSingleton {

    private static final Logger LOG = LoggerFactory.getLogger(LeftoverModelTasksRemoval.class);

    private final LeftoverModelTasks tasks;

    LeftoverModelTasksRemoval(LeftoverModelTasks tasks) {
        this.tasks = Objects.requireNonNull(tasks, "tasks");
    }

    @Override
    public void afterSingletonsInstantiated() {
        try {
            tasks.remove();
        } catch (RuntimeException e) {
            LOG.warn("Cannot remove leftover task containers: {}", e.getMessage());
        }
    }
}
