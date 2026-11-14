package com.linkintersystems.myai.adapter.sysfs;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

public record GpuNameDatabases(Path amdgpuIds, Path pciIds) {

    public GpuNameDatabases {
        Objects.requireNonNull(amdgpuIds, "amdgpuIds");
        Objects.requireNonNull(pciIds, "pciIds");
    }

    GpuNameSource sources(SysfsFiles files) {
        return new GpuNameSources(List.of(new ProductNameFile(), new AmdgpuIds(amdgpuIds, files), new PciIds(pciIds, files)));
    }
}
