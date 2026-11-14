package com.linkintersystems.myai.adapter.sysfs;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

record PciDevice(Path directory, SysfsFiles files) {

    private static final String HEX_PREFIX = "0x";

    PciDevice {
        Objects.requireNonNull(directory, "directory");
        Objects.requireNonNull(files, "files");
    }

    Optional<String> attribute(String name) {
        return files.read(directory.resolve(name));
    }

    Optional<String> hexAttribute(String name) {
        return attribute(name).map(value -> value.startsWith(HEX_PREFIX) ? value.substring(HEX_PREFIX.length()) : value);
    }
}
