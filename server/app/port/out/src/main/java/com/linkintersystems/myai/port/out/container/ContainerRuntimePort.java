package com.linkintersystems.myai.port.out.container;

import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.service.LlmServiceHostName;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.TaskResult;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

public interface ContainerRuntimePort {

    List<ManagedContainer> containers();

    ManagedContainer create(LlmServiceId service, List<LlmServiceHostName> hostNames, String fingerprint, ContainerSpec spec,
            Optional<RegistryCredential> pullCredential);

    void start(ManagedContainer container);

    void stop(ManagedContainer container);

    void remove(ManagedContainer container);

    void followLogs(ManagedContainer container, int tail, Predicate<String> lines);

    Set<ImageDigest> registryDigests(ManagedContainer container);

    default TaskResult runTask(LlmServiceId service, ContainerSpec task, Optional<RegistryCredential> pullCredential,
            Predicate<String> lines) {
        return runTask(service, task, pullCredential, TaskNetwork.NONE, lines);
    }

    TaskResult runTask(LlmServiceId service, ContainerSpec task, Optional<RegistryCredential> pullCredential,
            TaskNetwork network, Predicate<String> lines);

    TaskResult exec(ManagedContainer container, List<String> command, Predicate<String> lines);

    void removeTasks();
}
