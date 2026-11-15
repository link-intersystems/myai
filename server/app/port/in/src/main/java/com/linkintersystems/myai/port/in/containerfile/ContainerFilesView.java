package com.linkintersystems.myai.port.in.containerfile;

import com.linkintersystems.myai.domain.containerfile.ContainerPath;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import java.util.Objects;
import java.util.Optional;

public record ContainerFilesView(LlmServiceId service, LlmServiceName name, ContainerFilesState state,
        ContainerPath directory, DirectoryView listing, Optional<FileView> file) {

    public ContainerFilesView {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(directory, "directory");
        Objects.requireNonNull(listing, "listing");
        Objects.requireNonNull(file, "file");
    }
}
