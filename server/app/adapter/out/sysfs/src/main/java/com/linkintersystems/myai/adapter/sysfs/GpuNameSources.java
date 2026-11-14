package com.linkintersystems.myai.adapter.sysfs;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class GpuNameSources implements GpuNameSource {

    private final List<GpuNameSource> sources;

    GpuNameSources(List<GpuNameSource> sources) {
        this.sources = List.copyOf(Objects.requireNonNull(sources, "sources"));
    }

    @Override
    public Optional<String> nameOf(PciDevice gpu) {
        return sources.stream().flatMap(source -> source.nameOf(gpu).stream()).findFirst();
    }
}
