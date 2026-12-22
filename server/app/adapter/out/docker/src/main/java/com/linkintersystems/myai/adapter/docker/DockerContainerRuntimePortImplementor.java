package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.CreateContainerCmd;
import com.github.dockerjava.api.command.PullImageCmd;
import com.github.dockerjava.api.exception.DockerException;
import com.github.dockerjava.api.exception.NotFoundException;
import com.github.dockerjava.api.model.Container;
import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageReference;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.service.LlmServiceHostName;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.TaskResult;
import com.linkintersystems.myai.port.out.container.ContainerRuntimeException;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ImageBuildFailedException;
import com.linkintersystems.myai.port.out.container.ImagePullRejectedException;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.container.TaskNetwork;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public final class DockerContainerRuntimePortImplementor implements ContainerRuntimePort, AutoCloseable {

    private static final String RUNNING = "running";
    private static final String NO_NETWORK = "none";

    private final DockerClient docker;
    private final String network;
    private final ContainerHostConfig hostConfig;

    public DockerContainerRuntimePortImplementor(String dockerHost, String network, List<String> deviceGroups) {
        this.docker = new DockerClients().connect(Objects.requireNonNull(dockerHost, "dockerHost"));
        this.network = Objects.requireNonNull(network, "network");
        this.hostConfig = new ContainerHostConfig(Objects.requireNonNull(deviceGroups, "deviceGroups"));
    }

    @Override
    public List<ManagedContainer> containers() {
        return docker(() -> docker.listContainersCmd().withShowAll(true)
                .withLabelFilter(Map.of(ContainerLabels.MANAGED, "true")).exec().stream()
                .flatMap(container -> managed(container).stream())
                .toList());
    }

    @Override
    public ManagedContainer create(LlmServiceId service, List<LlmServiceHostName> hostNames, String fingerprint,
            ContainerSpec spec, Optional<RegistryCredential> pullCredential) {
        Objects.requireNonNull(hostNames, "hostNames");
        Objects.requireNonNull(pullCredential, "pullCredential");
        return docker(() -> {
            ensureImage(spec, pullCredential);
            String id = createCommand(service, fingerprint, spec).withAliases(aliases(hostNames)).exec().getId();
            return new ContainerLabels().container(id, new ContainerLabels().of(service, fingerprint, spec), false)
                    .orElseThrow();
        });
    }

    @Override
    public void start(ManagedContainer container) {
        docker(() -> docker.startContainerCmd(container.containerId()).exec());
    }

    @Override
    public void stop(ManagedContainer container) {
        docker(() -> docker.stopContainerCmd(container.containerId())
                .withTimeout(Math.toIntExact(container.stopTimeout().toSeconds())).exec());
    }

    @Override
    public void remove(ManagedContainer container) {
        docker(() -> docker.removeContainerCmd(container.containerId()).exec());
    }

    @Override
    public void followLogs(ManagedContainer container, int tail, Predicate<String> lines) {
        docker(() -> {
            try (LogLines callback = new LogLines(lines)) {
                docker.logContainerCmd(container.containerId()).withStdOut(true).withStdErr(true)
                        .withFollowStream(true).withTail(tail).exec(callback).awaitCompletion();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException e) {
                throw new ContainerRuntimeException("Cannot close the log stream", e);
            }
        });
    }

    @Override
    public Set<ImageDigest> registryDigests(ManagedContainer container) {
        return docker(() -> {
            String image = docker.inspectContainerCmd(container.containerId()).exec().getImageId();
            List<String> repoDigests = Objects.requireNonNullElse(docker.inspectImageCmd(image).exec().getRepoDigests(), List.of());
            return repoDigests.stream().filter(reference -> reference.contains("@"))
                    .map(reference -> new ImageDigest(reference.substring(reference.indexOf('@') + 1)))
                    .collect(Collectors.toUnmodifiableSet());
        });
    }

    @Override
    public TaskResult runTask(LlmServiceId service, ContainerSpec task, Optional<RegistryCredential> pullCredential,
            TaskNetwork network, Predicate<String> lines) {
        Objects.requireNonNull(network, "network");
        Objects.requireNonNull(lines, "lines");
        return docker(() -> {
            ensureImage(task, pullCredential);
            return new TaskContainer(docker, hostConfig).run(service, task, dockerNetwork(network), lines);
        });
    }

    @Override
    public TaskResult exec(ManagedContainer container, List<String> command, Predicate<String> lines) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(lines, "lines");
        return docker(() -> new StreamingExec(docker, container.containerId()).run(command, lines));
    }

    @Override
    public void removeTasks() {
        docker(() -> docker.listContainersCmd().withShowAll(true)
                .withLabelFilter(List.of(TaskContainer.TASK)).exec()
                .forEach(task -> docker.removeContainerCmd(task.getId()).withForce(true).exec()));
    }

    @Override
    public void close() throws IOException {
        docker.close();
    }

    private String dockerNetwork(TaskNetwork network) {
        return switch (network) {
            case NONE -> NO_NETWORK;
            case SERVICES -> this.network;
        };
    }

    private Optional<ManagedContainer> managed(Container container) {
        return new ContainerLabels().container(container.getId(), container.getLabels(), RUNNING.equals(container.getState()));
    }

    private void ensureImage(ContainerSpec spec, Optional<RegistryCredential> pullCredential) throws InterruptedException {
        if (isPresent(spec.image())) {
            return;
        }
        if (spec.buildContext().isPresent()) {
            new ContextImageBuild(docker).build(spec.image(), spec.buildContext().get());
        } else {
            pull(spec.image(), pullCredential);
        }
    }

    private boolean isPresent(String image) {
        try {
            docker.inspectImageCmd(image).exec();
            return true;
        } catch (NotFoundException e) {
            return false;
        }
    }

    private void pull(String image, Optional<RegistryCredential> pullCredential) throws InterruptedException {
        PullImageCmd pull = docker.pullImageCmd(image);
        pullCredential.ifPresent(credential -> pull.withAuthConfig(new PullAuthentication(credential).authConfig()));
        try {
            pull.start().awaitCompletion();
        } catch (RuntimeException e) {
            if (new PullRefusal(e).isRefusal()) {
                throw new ImagePullRejectedException(image, new RegistryHost(new ImageReference(image).repository()), e);
            }
            throw e;
        }
    }

    private CreateContainerCmd createCommand(LlmServiceId service, String fingerprint, ContainerSpec spec) {
        CreateContainerCmd command = docker.createContainerCmd(spec.image())
                .withName(new ContainerLabels().containerName(service))
                .withLabels(new ContainerLabels().of(service, fingerprint, spec))
                .withEnv(spec.environment().entrySet().stream().map(variable -> variable.getKey() + "=" + variable.getValue()).toList())
                .withStopTimeout(Math.toIntExact(spec.stopTimeout().toSeconds()))
                .withHostConfig(hostConfig.of(service, spec, network));
        if (!spec.entrypoint().isEmpty()) {
            command.withEntrypoint(spec.entrypoint());
        }
        if (!spec.command().isEmpty()) {
            command.withCmd(spec.command());
        }
        return command;
    }

    private List<String> aliases(List<LlmServiceHostName> hostNames) {
        return hostNames.stream().map(LlmServiceHostName::value).toList();
    }

    private <T> T docker(DockerCall<T> call) {
        try {
            return call.run();
        } catch (ImagePullRejectedException | ImageBuildFailedException e) {
            throw e;
        } catch (DockerException e) {
            throw new ContainerRuntimeException("Docker: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ContainerRuntimeException("Interrupted while waiting for Docker", e);
        } catch (RuntimeException e) {
            throw new ContainerRuntimeException("Docker: " + e.getMessage(), e);
        }
    }

    private void docker(Runnable call) {
        docker(() -> {
            call.run();
            return null;
        });
    }

    private interface DockerCall<T> {

        T run() throws InterruptedException;
    }
}
