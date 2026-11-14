package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.transport.DockerHttpClient;
import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.containerfile.DirectoryListing;
import com.linkintersystems.myai.domain.containerfile.FilePreview;
import com.linkintersystems.myai.domain.containerfile.PreviewDecoder;
import com.linkintersystems.myai.domain.containerfile.PreviewPart;
import com.linkintersystems.myai.domain.containerfile.ReadBudget;
import com.linkintersystems.myai.port.out.container.ContainerFilesPort;
import com.linkintersystems.myai.port.out.container.ContainerPathNotFoundException;
import com.linkintersystems.myai.port.out.container.ContainerRuntimeException;
import com.linkintersystems.myai.port.out.container.FileSink;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class DockerContainerFilesPortImplementor implements ContainerFilesPort, AutoCloseable {

    private final DockerHttpClient http;
    private final DockerClient docker;

    public DockerContainerFilesPortImplementor(String dockerHost) {
        this.http = new DockerClients().http(Objects.requireNonNull(dockerHost, "dockerHost"));
        this.docker = new DockerClients().connect(dockerHost);
    }

    @Override
    public DirectoryListing list(ManagedContainer container, ContainerPath directory, ReadBudget budget) {
        Objects.requireNonNull(budget, "budget");
        try (ArchiveResponse response = archiveOf(container).openFollowingLinks(directory)) {
            if (!response.stat().isDirectory()) {
                throw new ContainerPathNotFoundException(directory);
            }
            Optional<DirectoryListing> listed = execListing(container, directory, budget);
            if (listed.isPresent()) {
                return listed.get();
            }
            return new ArchiveDirectory(response).entries(budget);
        } catch (IOException e) {
            throw new ContainerRuntimeException("Docker: cannot list " + directory + ": " + e.getMessage(), e);
        }
    }

    @Override
    public FilePreview read(ManagedContainer container, ContainerPath file, ReadBudget budget, PreviewPart part,
            int bytes) {
        Objects.requireNonNull(budget, "budget");
        Objects.requireNonNull(part, "part");
        try (ArchiveResponse response = archiveOf(container).openFollowingLinks(file)) {
            if (response.stat().isDirectory()) {
                return new FilePreview.Unreadable(file + " is a directory");
            }
            if (part == PreviewPart.TAIL && response.stat().size() > bytes) {
                Optional<FilePreview> tail = execTail(container, file, budget, bytes, response.stat().size());
                if (tail.isPresent()) {
                    return tail.get();
                }
            }
            return new ArchiveFile(response).preview(budget, part, bytes);
        } catch (IOException e) {
            throw new ContainerRuntimeException("Docker: cannot read " + file + ": " + e.getMessage(), e);
        }
    }

    @Override
    public void download(ManagedContainer container, ContainerPath file, FileSink sink) {
        Objects.requireNonNull(sink, "sink");
        try (ArchiveResponse response = archiveOf(container).openFollowingLinks(file)) {
            if (response.stat().isDirectory()) {
                throw new ContainerPathNotFoundException(file);
            }
            new ArchiveFile(response).copyTo(file.name(), sink);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot download " + file + ": " + e.getMessage(), e);
        }
    }

    @Override
    public void close() throws IOException {
        http.close();
        docker.close();
    }

    private Optional<DirectoryListing> execListing(ManagedContainer container, ContainerPath directory, ReadBudget budget) {
        if (!container.isRunning()) {
            return Optional.empty();
        }
        return new ContainerExec(docker, container.containerId())
                .output(List.of("find", (directory.isRoot() ? "" : directory.value()) + "/.", "-mindepth", "1", "-maxdepth", "1", "-exec", "stat", "-c",
                        StatListing.FORMAT, "--", "{}", "+"), budget.time())
                .map(output -> new DirectoryListing(new StatListing().entries(output), true));
    }

    private Optional<FilePreview> execTail(ManagedContainer container, ContainerPath file, ReadBudget budget, int bytes,
            long size) {
        if (!container.isRunning()) {
            return Optional.empty();
        }
        return new ContainerExec(docker, container.containerId())
                .output(List.of("tail", "-c", String.valueOf(bytes), "--", file.value()), budget.time())
                .map(tail -> new PreviewDecoder().preview(tail, PreviewPart.TAIL, size));
    }

    private ContainerArchive archiveOf(ManagedContainer container) {
        return new ContainerArchive(http, Objects.requireNonNull(container, "container").containerId());
    }
}
