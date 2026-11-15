package com.linkintersystems.myai.port.in.containerfile;

import com.linkintersystems.myai.domain.containerfile.ContainerFileEntry;
import java.util.List;
import java.util.Objects;

public sealed interface DirectoryView {

    record Listed(List<ContainerFileEntry> entries, int hiddenEntries, boolean complete) implements DirectoryView {

        public Listed {
            entries = List.copyOf(Objects.requireNonNull(entries, "entries"));
        }
    }

    record NotFound() implements DirectoryView {
    }

    record NoContainer() implements DirectoryView {
    }
}
