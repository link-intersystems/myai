package com.linkintersystems.myai.domain.containerfile;

import java.util.List;
import java.util.Objects;

public record DirectoryListing(List<ContainerFileEntry> entries, boolean complete) {

    public DirectoryListing {
        entries = List.copyOf(Objects.requireNonNull(entries, "entries"));
    }
}
