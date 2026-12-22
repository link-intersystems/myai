package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.plugin.api.CommandSite;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.ModelManagement;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.TaskResult;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.container.TaskNetwork;
import com.linkintersystems.myai.port.out.http.ServiceHttpPort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public final class ModelManagedService {

    private final LlmService service;
    private final ProvidedLlmServiceType type;
    private final LlmServiceConfig config;
    private final ContainerRuntimePort runtime;
    private final ServiceHttpPort http;
    private final PullCredentials pullCredentials;

    ModelManagedService(LlmService service, ProvidedLlmServiceType type, LlmServiceConfig config,
            ContainerRuntimePort runtime, ServiceHttpPort http, PullCredentials pullCredentials) {
        this.service = Objects.requireNonNull(service, "service");
        this.type = Objects.requireNonNull(type, "type");
        this.config = Objects.requireNonNull(config, "config");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.http = Objects.requireNonNull(http, "http");
        this.pullCredentials = Objects.requireNonNull(pullCredentials, "pullCredentials");
    }

    public LlmService service() {
        return service;
    }

    public LlmServiceConfig config() {
        return config;
    }

    public ModelManagement management() {
        return (ModelManagement) type.type();
    }

    public CommandSite site() {
        return runningContainer().isPresent() ? CommandSite.SERVICE : CommandSite.TASK_CONTAINER;
    }

    public TaskResult run(CommandSite site, List<String> command, Predicate<String> lines) {
        Objects.requireNonNull(site, "site");
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(lines, "lines");
        return switch (site) {
            case SERVICE -> runtime.exec(runningContainer()
                    .orElseThrow(() -> new IllegalStateException(service.name().value() + " is not running")), command, lines);
            case TASK_CONTAINER -> runInTaskContainer(command, lines);
        };
    }

    public Optional<ServiceConnection> connection() {
        return new ServiceAddresses(runtime).addressOf(service, type, config).map(address -> new HttpServiceConnection(
                address, new ServiceCredentials().headersFor(type.type(), config), http));
    }

    private TaskResult runInTaskContainer(List<String> command, Predicate<String> lines) {
        ContainerSpec task = new ModelTaskSpec(((ManagedLlmServiceType) type.type()).containerSpec(config)).running(command);
        return runtime.runTask(service.id(), task, pullCredentials.of(task.image()), TaskNetwork.SERVICES, lines);
    }

    private Optional<ManagedContainer> runningContainer() {
        return new ServiceContainers(runtime).of(service.id()).filter(ManagedContainer::isRunning);
    }
}
