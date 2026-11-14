package com.linkintersystems.myai.application.containerfile;

import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.containerfile.ContainerFileNotFoundException;
import com.linkintersystems.myai.port.in.containerfile.DownloadContainerFilePort;
import com.linkintersystems.myai.port.in.containerfile.DownloadSink;
import com.linkintersystems.myai.port.out.container.ContainerFilesPort;
import com.linkintersystems.myai.port.out.container.ContainerFilesSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.container.ContainerPathNotFoundException;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.util.Objects;

public final class DownloadContainerFilePortImplementor implements DownloadContainerFilePort {

    private final ContainerFilesAccess access;
    private final ContainerFilesPort files;

    public DownloadContainerFilePortImplementor(LlmServiceRepositoryPort repository, ContainerRuntimePort runtime,
            ContainerFilesPort files, ContainerFilesSettingsRepositoryPort settings) {
        this.access = new ContainerFilesAccess(repository, runtime, settings);
        this.files = Objects.requireNonNull(files, "files");
    }

    @Override
    public void download(LlmServiceId service, ContainerPath file, DownloadSink sink) {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(sink, "sink");
        ContainerFilesAccess.Granted granted = access.grant(service);
        ManagedContainer container = granted.container()
                .orElseThrow(() -> new ContainerFileNotFoundException(granted.service().name().value() + " has no container"));
        try {
            files.download(container, file, sink::open);
        } catch (ContainerPathNotFoundException e) {
            throw new ContainerFileNotFoundException(e.getMessage());
        }
    }
}
