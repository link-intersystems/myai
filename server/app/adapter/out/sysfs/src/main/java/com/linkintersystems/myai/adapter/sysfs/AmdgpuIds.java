package com.linkintersystems.myai.adapter.sysfs;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

final class AmdgpuIds implements GpuNameSource {

    private static final String AMD_VENDOR = "1002";
    private static final String COMMENT = "#";
    private static final int ENTRY_FIELDS = 3;

    private final Path file;
    private final SysfsFiles files;

    AmdgpuIds(Path file, SysfsFiles files) {
        this.file = Objects.requireNonNull(file, "file");
        this.files = Objects.requireNonNull(files, "files");
    }

    @Override
    public Optional<String> nameOf(PciDevice gpu) {
        if (!gpu.hexAttribute("vendor").filter(AMD_VENDOR::equalsIgnoreCase).isPresent()) {
            return Optional.empty();
        }
        return gpu.hexAttribute("device")
                .flatMap(device -> gpu.hexAttribute("revision").flatMap(revision -> nameOf(device, revision)));
    }

    private Optional<String> nameOf(String device, String revision) {
        return files.search(file, lines -> lines
                .filter(line -> !line.startsWith(COMMENT))
                .map(line -> line.split(",", ENTRY_FIELDS))
                .filter(entry -> entry.length == ENTRY_FIELDS)
                .filter(entry -> entry[0].strip().equalsIgnoreCase(device) && entry[1].strip().equalsIgnoreCase(revision))
                .map(entry -> entry[2].strip())
                .filter(name -> !name.isEmpty())
                .findFirst());
    }
}
