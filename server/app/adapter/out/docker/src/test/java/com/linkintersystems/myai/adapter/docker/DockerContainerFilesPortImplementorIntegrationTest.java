package com.linkintersystems.myai.adapter.docker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assumptions.assumeThat;

import com.github.dockerjava.api.DockerClient;
import com.linkintersystems.myai.domain.containerfile.ContainerFileEntry;
import com.linkintersystems.myai.domain.containerfile.ContainerFileKind;
import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.DirectoryListing;
import com.linkintersystems.myai.domain.containerfile.FilePreview;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import com.linkintersystems.myai.domain.containerfile.ReadBudget;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.container.ContainerPathNotFoundException;
import com.linkintersystems.myai.port.out.container.ContainerState;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DockerContainerFilesPortImplementorIntegrationTest {

    private static final String DOCKER_HOST = System.getProperty("myai.test.docker-host", "unix:///var/run/docker.sock");
    private static final String IMAGE = System.getProperty("myai.test.image", "myai-test/busybox:1");
    private static final ReadBudget SMALL_BUDGET = new ReadBudget(Duration.ofSeconds(30), 16L * 1024 * 1024);
    private static final ReadBudget LARGE_BUDGET = new ReadBudget(Duration.ofSeconds(30), 200L * 1024 * 1024);
    private static final Instant MODIFIED = Instant.parse("2026-11-14T09:41:00Z");

    private DockerClient docker;
    private DockerContainerFilesPortImplementor files;
    private ManagedContainer container;

    @BeforeEach
    void createAStoppedContainerWithFiles() throws IOException {
        docker = new DockerClients().connect(DOCKER_HOST);
        assumeThat(imageAvailable()).as("Docker at " + DOCKER_HOST + " with image " + IMAGE + " is needed").isTrue();
        String id = docker.createContainerCmd(IMAGE).withCmd("true").exec().getId();
        container = new ManagedContainer(id, new LlmServiceId("it-files"), "f", Duration.ofSeconds(1),
                URI.create("http://it:1"), ContainerState.STOPPED);
        docker.copyArchiveToContainerCmd(id).withRemotePath("/").withTarInputStream(new ByteArrayInputStream(tar())).exec();
        files = new DockerContainerFilesPortImplementor(DOCKER_HOST);
    }

    @AfterEach
    void removeTheContainer() throws IOException {
        if (files != null) {
            files.close();
            docker.removeContainerCmd(container.containerId()).withForce(true).exec();
        }
        docker.close();
    }

    @Test
    void listsOnlyTheDirectEntriesOfADirectoryOfAStoppedContainer() {
        DirectoryListing listing = files.list(container, new ContainerPath("/data"), LARGE_BUDGET);

        assertThat(listing.complete()).isTrue();
        assertThat(listing.entries()).containsExactlyInAnyOrder(
                new ContainerFileEntry("logs", ContainerFileKind.DIRECTORY, 0, MODIFIED, Optional.empty()),
                new ContainerFileEntry("current", ContainerFileKind.SYMLINK, 0, MODIFIED, Optional.of("logs")),
                new ContainerFileEntry("big.bin", ContainerFileKind.FILE, 20L * 1024 * 1024, MODIFIED, Optional.empty()));
    }

    @Test
    void listsTheRootAndFollowsASymlinkedDirectory() {
        assertThat(files.list(container, ContainerPath.ROOT, LARGE_BUDGET).entries()).extracting(ContainerFileEntry::name)
                .contains("bin", "data");
        assertThat(files.list(container, new ContainerPath("/data/current"), LARGE_BUDGET).entries())
                .extracting(ContainerFileEntry::name).containsExactlyInAnyOrder("server.log", "empty.log");
    }

    @Test
    void stopsListingWhenTheReadBudgetRunsOut() {
        DirectoryListing listing = files.list(container, ContainerPath.ROOT, SMALL_BUDGET);

        assertThat(listing.complete()).isFalse();
    }

    @Test
    void readsTheTailOrTheHeadOfAFile() {
        ContainerPath log = new ContainerPath("/data/logs/server.log");

        assertThat(files.read(container, log, SMALL_BUDGET, PreviewPart.TAIL, 17))
                .isEqualTo(new FilePreview.Text("line 2\nlast line\n", PreviewPart.TAIL, 24, true));
        assertThat(files.read(container, log, SMALL_BUDGET, PreviewPart.HEAD, 7))
                .isEqualTo(new FilePreview.Text("line 1\n", PreviewPart.HEAD, 24, true));
        assertThat(files.read(container, log, SMALL_BUDGET, PreviewPart.TAIL, 4096))
                .isEqualTo(new FilePreview.Text("line 1\nline 2\nlast line\n", PreviewPart.TAIL, 24, false));
        assertThat(files.read(container, new ContainerPath("/data/logs/empty.log"), SMALL_BUDGET, PreviewPart.TAIL, 16))
                .isEqualTo(new FilePreview.Empty());
    }

    @Test
    void readsTheHeadInsteadWhenTheTailIsBeyondTheReadBudget() {
        FilePreview preview = files.read(container, new ContainerPath("/data/big.bin"), SMALL_BUDGET, PreviewPart.TAIL, 16 * 1024);

        assertThat(preview).isEqualTo(new FilePreview.Text("a".repeat(16 * 1024), PreviewPart.HEAD, 20L * 1024 * 1024, true));
    }

    @Test
    void streamsADownloadInChunksWithTheSizeFromDocker() throws IOException {
        ChunkCountingStream received = new ChunkCountingStream();
        StringBuilder opened = new StringBuilder();

        files.download(container, new ContainerPath("/data/big.bin"), (name, size) -> {
            opened.append(name).append(' ').append(size);
            return received;
        });

        assertThat(opened).hasToString("big.bin " + 20L * 1024 * 1024);
        assertThat(received.total).isEqualTo(20L * 1024 * 1024);
        assertThat(received.largestChunk).isLessThanOrEqualTo(1024 * 1024);
        assertThat(received.closed).isTrue();
    }

    @Test
    void downloadsTheTargetOfASymlinkAndRefusesDirectories() {
        ByteArrayOutputStream received = new ByteArrayOutputStream();

        files.download(container, new ContainerPath("/data/current/server.log"), (name, size) -> received);

        assertThat(received.toString(StandardCharsets.UTF_8)).isEqualTo("line 1\nline 2\nlast line\n");
        assertThatThrownBy(() -> files.download(container, new ContainerPath("/data/logs"), (name, size) -> received))
                .isInstanceOf(ContainerPathNotFoundException.class);
    }

    @Test
    void reportsAMissingPath() {
        assertThatThrownBy(() -> files.list(container, new ContainerPath("/nope"), SMALL_BUDGET))
                .isInstanceOf(ContainerPathNotFoundException.class);
        assertThatThrownBy(() -> files.read(container, new ContainerPath("/nope.log"), SMALL_BUDGET, PreviewPart.TAIL, 16))
                .isInstanceOf(ContainerPathNotFoundException.class);
    }

    private static final class ChunkCountingStream extends OutputStream {

        private long total;
        private int largestChunk;
        private boolean closed;

        @Override
        public void write(int value) {
            write(new byte[] {(byte) value}, 0, 1);
        }

        @Override
        public void write(byte[] bytes, int offset, int length) {
            total += length;
            largestChunk = Math.max(largestChunk, length);
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    private boolean imageAvailable() {
        try {
            docker.inspectImageCmd(IMAGE).exec();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private byte[] tar() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (TarArchiveOutputStream tar = new TarArchiveOutputStream(bytes)) {
            tar.setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_POSIX);
            directory(tar, "data/");
            directory(tar, "data/logs/");
            file(tar, "data/logs/server.log", "line 1\nline 2\nlast line\n".getBytes(StandardCharsets.UTF_8));
            file(tar, "data/logs/empty.log", new byte[0]);
            file(tar, "data/big.bin", "a".repeat(20 * 1024 * 1024).getBytes(StandardCharsets.UTF_8));
            TarArchiveEntry link = new TarArchiveEntry("data/current", TarArchiveEntry.LF_SYMLINK);
            link.setLinkName("logs");
            link.setModTime(MODIFIED.toEpochMilli());
            tar.putArchiveEntry(link);
            tar.closeArchiveEntry();
        }
        return bytes.toByteArray();
    }

    private void directory(TarArchiveOutputStream tar, String name) throws IOException {
        TarArchiveEntry entry = new TarArchiveEntry(name);
        entry.setModTime(MODIFIED.toEpochMilli());
        tar.putArchiveEntry(entry);
        tar.closeArchiveEntry();
    }

    private void file(TarArchiveOutputStream tar, String name, byte[] content) throws IOException {
        TarArchiveEntry entry = new TarArchiveEntry(name);
        entry.setSize(content.length);
        entry.setModTime(MODIFIED.toEpochMilli());
        tar.putArchiveEntry(entry);
        tar.write(content);
        tar.closeArchiveEntry();
    }
}
