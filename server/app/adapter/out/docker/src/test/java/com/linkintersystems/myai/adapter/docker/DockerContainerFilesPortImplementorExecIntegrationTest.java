package com.linkintersystems.myai.adapter.docker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.github.dockerjava.api.DockerClient;
import com.linkintersystems.myai.domain.containerfile.ContainerFileEntry;
import com.linkintersystems.myai.domain.containerfile.ContainerFileKind;
import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.DirectoryListing;
import com.linkintersystems.myai.domain.containerfile.FilePreview;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import com.linkintersystems.myai.domain.containerfile.ReadBudget;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.container.ContainerState;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DockerContainerFilesPortImplementorExecIntegrationTest {

    private static final String DOCKER_HOST = System.getProperty("myai.test.docker-host", "unix:///var/run/docker.sock");
    private static final String IMAGE = System.getProperty("myai.test.image", "myai-test/busybox:1");
    private static final ReadBudget SMALL_BUDGET = new ReadBudget(Duration.ofSeconds(30), 16L * 1024 * 1024);

    private final List<String> containers = new ArrayList<>();
    private DockerClient docker;
    private DockerContainerFilesPortImplementor files;

    @BeforeEach
    void connect() {
        docker = new DockerClients().connect(DOCKER_HOST);
        assumeThat(imageAvailable()).as("Docker at " + DOCKER_HOST + " with image " + IMAGE + " is needed").isTrue();
        files = new DockerContainerFilesPortImplementor(DOCKER_HOST);
    }

    @AfterEach
    void removeTheContainers() throws IOException {
        if (files != null) {
            files.close();
        }
        containers.forEach(id -> docker.removeContainerCmd(id).withForce(true).exec());
        docker.close();
    }

    @Test
    void listsADirectoryCompletelyEvenWhenItsSubtreeExceedsTheReadBudget() throws IOException {
        ManagedContainer container = runningContainer(List.of());

        DirectoryListing listing = files.list(container, new ContainerPath("/data"), SMALL_BUDGET);

        assertThat(listing.complete()).isTrue();
        assertThat(listing.entries()).extracting(ContainerFileEntry::name, ContainerFileEntry::kind, ContainerFileEntry::size,
                ContainerFileEntry::linkTarget).containsExactlyInAnyOrder(
                tuple("logs", ContainerFileKind.DIRECTORY, 0L, Optional.empty()),
                tuple("current", ContainerFileKind.SYMLINK, 0L, Optional.of("logs")),
                tuple("big.bin", ContainerFileKind.FILE, ContainerFilesFixture.BIG_FILE_SIZE, Optional.empty()));
    }

    @Test
    void listsASymlinkedDirectory() throws IOException {
        ManagedContainer container = runningContainer(List.of());

        assertThat(files.list(container, new ContainerPath("/data/current"), SMALL_BUDGET).entries())
                .extracting(ContainerFileEntry::name).containsExactlyInAnyOrder("server.log", "empty.log");
    }

    @Test
    void readsTheTailOfAFileEvenWhenItLiesBeyondTheReadBudget() throws IOException {
        ManagedContainer container = runningContainer(List.of());

        FilePreview preview = files.read(container, new ContainerPath("/data/big.bin"), SMALL_BUDGET, PreviewPart.TAIL, 16 * 1024);

        assertThat(preview).isEqualTo(new FilePreview.Text("a".repeat(16 * 1024 - 1) + "z", PreviewPart.TAIL,
                ContainerFilesFixture.BIG_FILE_SIZE, true));
    }

    @Test
    void fallsBackToTheArchiveWhenTheContainerLacksTheTools() throws IOException {
        ManagedContainer container = runningContainer(List.of("PATH=/nonexistent"));

        assertThat(files.list(container, new ContainerPath("/data"), SMALL_BUDGET).complete()).isFalse();
        assertThat(files.read(container, new ContainerPath("/data/big.bin"), SMALL_BUDGET, PreviewPart.TAIL, 16 * 1024))
                .isInstanceOfSatisfying(FilePreview.Text.class, text -> assertThat(text.part()).isEqualTo(PreviewPart.HEAD));
    }

    private ManagedContainer runningContainer(List<String> environment) throws IOException {
        String id = docker.createContainerCmd(IMAGE).withCmd("/bin/sleep", "300").withEnv(environment).exec().getId();
        containers.add(id);
        docker.copyArchiveToContainerCmd(id).withRemotePath("/")
                .withTarInputStream(new ByteArrayInputStream(new ContainerFilesFixture().tar())).exec();
        docker.startContainerCmd(id).exec();
        return new ManagedContainer(id, new LlmServiceId("it-exec"), "f", Duration.ofSeconds(1), URI.create("http://it:1"),
                ContainerState.RUNNING);
    }

    private boolean imageAvailable() {
        try {
            docker.inspectImageCmd(IMAGE).exec();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }
}
