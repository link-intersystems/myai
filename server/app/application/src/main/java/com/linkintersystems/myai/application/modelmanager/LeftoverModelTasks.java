package com.linkintersystems.myai.application.modelmanager;

import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import java.util.Objects;

public final class LeftoverModelTasks {

    private final ContainerRuntimePort runtime;

    public LeftoverModelTasks(ContainerRuntimePort runtime) {
        this.runtime = Objects.requireNonNull(runtime, "runtime");
    }

    public void remove() {
        runtime.removeTasks();
    }
}
