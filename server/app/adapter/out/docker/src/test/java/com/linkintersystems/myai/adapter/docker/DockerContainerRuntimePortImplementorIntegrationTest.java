package com.linkintersystems.myai.adapter.docker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.InspectContainerResponse;
import com.github.dockerjava.api.exception.NotFoundException;
import com.linkintersystems.myai.domain.image.ImageDigest;
import com.linkintersystems.myai.domain.service.LlmServiceHostName;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.ContainerVolume;
import com.linkintersystems.myai.plugin.api.ImageBuildContext;
import com.linkintersystems.myai.plugin.api.TaskResult;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.container.TaskNetwork;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DockerContainerRuntimePortImplementorIntegrationTest {

    private static final String DOCKER_HOST = System.getProperty("myai.test.docker-host", "unix:///var/run/docker.sock");
    private static final String IMAGE = System.getProperty("myai.test.image", "myai-test/busybox:1");

    private final String suffix = UUID.randomUUID().toString().substring(0, 8);
    private final LlmServiceId service = new LlmServiceId("it-" + suffix);
    private final String network = "myai-it-" + suffix;
    private final List<String> foreignContainers = new ArrayList<>();
    private DockerClient docker;
    private DockerContainerRuntimePortImplementor runtime;

    @BeforeEach
    void connect() {
        docker = new DockerClients().connect(DOCKER_HOST);
        assumeTrue(isReachable(), "Docker at " + DOCKER_HOST + " with image " + IMAGE + " is needed");
        docker.createNetworkCmd().withName(network).exec();
        runtime = new DockerContainerRuntimePortImplementor(DOCKER_HOST, network, List.of("44"));
    }

    @AfterEach
    void cleanUp() throws IOException {
        if (runtime == null) {
            return;
        }
        runtime.close();
        docker.listContainersCmd().withShowAll(true).withNameFilter(List.of("myai-" + service.value())).exec()
                .forEach(container -> docker.removeContainerCmd(container.getId()).withForce(true).exec());
        foreignContainers.forEach(id -> docker.removeContainerCmd(id).withForce(true).exec());
        docker.removeNetworkCmd(network).exec();
        docker.listVolumesCmd().exec().getVolumes().stream()
                .filter(volume -> volume.getName().startsWith("myai-" + service.value()))
                .forEach(volume -> docker.removeVolumeCmd(volume.getName()).exec());
    }

    @Test
    void createsALabelledContainerOnTheNetworkThatStartsLogsStopsAndIsRemoved() {
        ContainerSpec spec = new ContainerSpec.Builder(IMAGE, 8000)
                .command(List.of("/bin/sh", "-c", "echo \"hello $GREETING\"; echo second; exec sleep 300"))
                .environment("GREETING", "world")
                .volume(new ContainerVolume("models", "/models", false))
                .shmSizeBytes(64L * 1024 * 1024)
                .unlimitedMemlock()
                .stopTimeout(Duration.ofSeconds(1))
                .build();

        ManagedContainer created = runtime.create(service, List.of(new LlmServiceHostName("searxng")), "abc123", spec, Optional.empty());
        runtime.start(created);

        InspectContainerResponse inspected = docker.inspectContainerCmd(created.containerId()).exec();
        assertThat(inspected.getName()).isEqualTo("/myai-" + service.value());
        assertThat(inspected.getHostConfig().getNetworkMode()).isEqualTo(network);
        assertThat(inspected.getNetworkSettings().getNetworks().get(network).getAliases()).contains("searxng");
        assertThat(inspected.getHostConfig().getShmSize()).isEqualTo(64L * 1024 * 1024);
        assertThat(inspected.getMounts()).anySatisfy(mount -> assertThat(mount.getName()).isEqualTo("myai-" + service.value() + "-models"));
        assertThat(managed()).singleElement().satisfies(container -> {
            assertThat(container.isRunning()).isTrue();
            assertThat(container.fingerprint()).isEqualTo("abc123");
            assertThat(container.stopTimeout()).isEqualTo(Duration.ofSeconds(1));
            assertThat(container.address()).hasToString("http://myai-" + service.value() + ":8000");
        });

        List<String> lines = new ArrayList<>();
        runtime.followLogs(created, 100, line -> lines.add(line) && lines.size() < 2);
        assertThat(lines).containsExactly("hello world", "second");

        runtime.stop(created);
        assertThat(managed()).singleElement().satisfies(container -> assertThat(container.isRunning()).isFalse());

        runtime.remove(created);
        assertThat(managed()).isEmpty();
    }

    @Test
    void runsATaskWithTheServicesVolumesWithoutNetworkAndRemovesIt() {
        ContainerVolume models = new ContainerVolume("models", "/models", false);
        ContainerSpec writer = new ContainerSpec.Builder(IMAGE, 80).volume(models)
                .entrypoint(List.of("/bin/sh", "-c", "echo quantized > /models/out; echo written; exit 3")).build();
        ContainerSpec reader = new ContainerSpec.Builder(IMAGE, 80).volume(models)
                .entrypoint(List.of("/bin/sh", "-c", "cat /models/out; ls /sys/class/net")).build();
        List<String> lines = new ArrayList<>();

        TaskResult written = runtime.runTask(service, writer, Optional.empty(), lines::add);
        TaskResult read = runtime.runTask(service, reader, Optional.empty(), lines::add);

        assertThat(written).isEqualTo(new TaskResult(3, false));
        assertThat(read.succeeded()).isTrue();
        assertThat(lines).containsExactly("written", "quantized", "lo");
        assertThat(runtime.containers()).isEmpty();
        assertThat(docker.listContainersCmd().withShowAll(true).withNameFilter(List.of("myai-" + service.value())).exec()).isEmpty();
    }

    @Test
    void stopsATaskWhenItsLogLinesAreNoLongerWanted() {
        ContainerSpec endless = new ContainerSpec.Builder(IMAGE, 80).stopTimeout(Duration.ofSeconds(1))
                .entrypoint(List.of("/bin/sh", "-c", "trap 'exit 143' TERM; while true; do echo tick; sleep 0.2; done")).build();

        TaskResult result = runtime.runTask(service, endless, Optional.empty(), line -> false);

        assertThat(result.cancelled()).isTrue();
        assertThat(docker.listContainersCmd().withShowAll(true).withNameFilter(List.of("myai-" + service.value())).exec()).isEmpty();
    }

    @Test
    void runsATaskOnTheServicesNetworkWhenAsked() {
        ContainerSpec interfaces = new ContainerSpec.Builder(IMAGE, 80)
                .entrypoint(List.of("/bin/sh", "-c", "ls /sys/class/net")).build();
        List<String> lines = new ArrayList<>();

        TaskResult result = runtime.runTask(service, interfaces, Optional.empty(), TaskNetwork.SERVICES, lines::add);

        assertThat(result.succeeded()).isTrue();
        assertThat(lines).contains("lo").anySatisfy(line -> assertThat(line).startsWith("eth"));
    }

    @Test
    void passesALongLineOfATaskWhole() {
        ContainerSpec longLine = new ContainerSpec.Builder(IMAGE, 80)
                .entrypoint(List.of("/bin/sh", "-c", "head -c 60000 /dev/zero | tr '\\0' x; echo; echo end")).build();
        List<String> lines = new ArrayList<>();

        runtime.runTask(service, longLine, Optional.empty(), lines::add);

        assertThat(lines).hasSize(2);
        assertThat(lines.getFirst()).hasSize(60000);
        assertThat(lines.getLast()).isEqualTo("end");
    }

    @Test
    void execStreamsTheOutputLinesOfACommandInARunningContainer() {
        ManagedContainer running = startedSleeper();
        List<String> lines = new ArrayList<>();

        TaskResult result = runtime.exec(running, List.of("/bin/sh", "-c", "echo one; echo two >&2; printf 'three'; exit 4"),
                lines::add);

        assertThat(result).isEqualTo(new TaskResult(4, false));
        assertThat(lines).containsExactlyInAnyOrder("one", "two", "three");
    }

    @Test
    void execTerminatesTheCommandWhenItsLinesAreNoLongerWanted() {
        ManagedContainer running = startedSleeper();

        TaskResult result = runtime.exec(running,
                List.of("/bin/sh", "-c", "trap 'exit 143' TERM; while true; do echo tick; sleep 0.2; done"), line -> false);

        assertThat(result).isEqualTo(new TaskResult(143, true));
    }

    @Test
    void removesLeftoverTaskContainers() {
        String leftover = docker.createContainerCmd(IMAGE).withCmd("sleep", "300")
                .withName("myai-" + service.value() + "-task-leftover")
                .withLabels(Map.of(TaskContainer.TASK, service.value())).exec().getId();
        foreignContainers.add(leftover);

        runtime.removeTasks();

        assertThat(docker.listContainersCmd().withShowAll(true).withIdFilter(List.of(leftover)).exec()).isEmpty();
        foreignContainers.remove(leftover);
    }

    private ManagedContainer startedSleeper() {
        ContainerSpec spec = new ContainerSpec.Builder(IMAGE, 8000).command(List.of("sleep", "300"))
                .stopTimeout(Duration.ofSeconds(1)).build();
        ManagedContainer created = runtime.create(service, List.of(), "abc123", spec, Optional.empty());
        runtime.start(created);
        return created;
    }

    @Test
    void anImageThatWasNotPulledFromARegistryHasNoRegistryDigest() {
        ManagedContainer created = runtime.create(service, List.of(), "abc123",
                new ContainerSpec.Builder(IMAGE, 8000).command(List.of("sleep", "300")).build(), Optional.empty());
        try {
            assertThat(runtime.registryDigests(created)).isEqualTo(Set.copyOf(docker.inspectImageCmd(IMAGE).exec().getRepoDigests().stream()
                    .map(reference -> new ImageDigest(reference.substring(reference.indexOf('@') + 1))).toList()));
        } finally {
            runtime.remove(created);
        }
    }

    @Test
    void buildsAMissingImageFromItsBuildContext() {
        String built = "myai-it/built:" + suffix;
        ContainerSpec spec = new ContainerSpec.Builder(built, 8000).command(List.of("sleep", "300"))
                .buildContext(new DockerfileContext("FROM " + IMAGE + "\nLABEL it.suffix=" + suffix + "\n")).build();
        try {
            ManagedContainer created = runtime.create(service, List.of(), "abc123", spec, Optional.empty());

            assertThat(docker.inspectImageCmd(built).exec().getConfig().getLabels()).containsEntry("it.suffix", suffix);
            runtime.remove(created);
        } finally {
            docker.removeImageCmd(built).withForce(true).exec();
        }
    }

    @Test
    void ignoresContainersItDidNotCreate() {
        foreignContainers.add(docker.createContainerCmd(IMAGE).withName("myai-foreign-" + suffix)
                .withCmd("sleep", "300").exec().getId());

        assertThat(runtime.containers()).noneMatch(container -> foreignContainers.contains(container.containerId()));
    }

    private List<ManagedContainer> managed() {
        return runtime.containers().stream().filter(container -> container.service().equals(service)).toList();
    }

    private boolean isReachable() {
        try {
            docker.pingCmd().exec();
            docker.inspectImageCmd(IMAGE).exec();
            return true;
        } catch (NotFoundException e) {
            return false;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private record DockerfileContext(String dockerfile) implements ImageBuildContext {

        @Override
        public InputStream open() throws IOException {
            byte[] content = dockerfile.getBytes(StandardCharsets.UTF_8);
            ByteArrayOutputStream tar = new ByteArrayOutputStream();
            try (TarArchiveOutputStream out = new TarArchiveOutputStream(tar)) {
                TarArchiveEntry entry = new TarArchiveEntry("Dockerfile");
                entry.setSize(content.length);
                out.putArchiveEntry(entry);
                out.write(content);
                out.closeArchiveEntry();
            }
            return new ByteArrayInputStream(tar.toByteArray());
        }
    }
}
