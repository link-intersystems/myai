package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.command.CreateContainerCmd;
import com.github.dockerjava.api.command.PullImageCmd;
import com.github.dockerjava.api.exception.DockerException;
import com.github.dockerjava.api.exception.NotFoundException;
import com.github.dockerjava.api.model.AccessMode;
import com.github.dockerjava.api.model.Bind;
import com.github.dockerjava.api.model.Container;
import com.github.dockerjava.api.model.Device;
import com.github.dockerjava.api.model.Frame;
import com.github.dockerjava.api.model.HostConfig;
import com.github.dockerjava.api.model.Ulimit;
import com.github.dockerjava.api.model.Volume;
import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.image.ImageReference;
import com.linkintersystems.myai.domain.registry.RegistryCredential;
import com.linkintersystems.myai.domain.registry.RegistryHost;
import com.linkintersystems.myai.domain.service.LlmServiceHostName;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.ContainerVolume;
import com.linkintersystems.myai.plugin.api.HostMount;
import com.linkintersystems.myai.port.out.container.ContainerRuntimeException;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ImageBuildFailedException;
import com.linkintersystems.myai.port.out.container.ImagePullRejectedException;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class DockerContainerRuntimePortImplementor implements ContainerRuntimePort, AutoCloseable {

    private static final String NAME_PREFIX = "myai-";
    private static final String RUNNING = "running";

    private final DockerClient docker;
    private final String network;
    private final List<String> deviceGroups;

    public DockerContainerRuntimePortImplementor(String dockerHost, String network, List<String> deviceGroups) {
        this.docker = new DockerClients().connect(Objects.requireNonNull(dockerHost, "dockerHost"));
        this.network = Objects.requireNonNull(network, "network");
        this.deviceGroups = List.copyOf(Objects.requireNonNull(deviceGroups, "deviceGroups"));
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
    public void close() throws IOException {
        docker.close();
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
                .withHostConfig(hostConfig(service, spec));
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

    private HostConfig hostConfig(LlmServiceId service, ContainerSpec spec) {
        HostConfig host = HostConfig.newHostConfig()
                .withNetworkMode(network)
                .withDevices(spec.deviceNodes().stream().map(node -> new Device("rwm", node, node)).toList())
                .withGroupAdd(groups(spec))
                .withBinds(Stream.concat(spec.volumes().stream().map(volume -> bind(service, volume)),
                        spec.hostMounts().stream().map(this::bind)).toList());
        if (spec.shmSizeBytes() > 0) {
            host.withShmSize(spec.shmSizeBytes());
        }
        if (spec.unlimitedMemlock()) {
            host.withUlimits(List.of(new Ulimit("memlock", -1L, -1L)));
        }
        return host;
    }

    private List<String> groups(ContainerSpec spec) {
        Stream<String> deviceAccess = spec.deviceNodes().isEmpty() ? Stream.empty() : deviceGroups.stream();
        return Stream.concat(spec.groups().stream(), deviceAccess).distinct().toList();
    }

    private Bind bind(HostMount mount) {
        return new Bind(mount.hostPath(), new Volume(mount.target()), mount.readOnly() ? AccessMode.ro : AccessMode.rw);
    }

    private Bind bind(LlmServiceId service, ContainerVolume volume) {
        String name = NAME_PREFIX + service.value() + "-" + volume.name();
        return new Bind(name, new Volume(volume.target()), volume.readOnly() ? AccessMode.ro : AccessMode.rw);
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

    private static final class LogLines extends ResultCallback.Adapter<Frame> {

        private final Predicate<String> lines;

        LogLines(Predicate<String> lines) {
            this.lines = Objects.requireNonNull(lines, "lines");
        }

        @Override
        public void onNext(Frame frame) {
            String payload = new String(frame.getPayload(), StandardCharsets.UTF_8);
            if (!payload.lines().allMatch(lines)) {
                closeStream();
            }
        }

        private void closeStream() {
            try {
                close();
            } catch (IOException e) {
                throw new ContainerRuntimeException("Cannot close the log stream", e);
            }
        }
    }
}
