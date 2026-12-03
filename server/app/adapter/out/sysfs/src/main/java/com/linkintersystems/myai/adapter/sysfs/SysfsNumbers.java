package com.linkintersystems.myai.adapter.sysfs;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

final class SysfsNumbers {

    private final SysfsFiles files;

    SysfsNumbers(SysfsFiles files) {
        this.files = Objects.requireNonNull(files, "files");
    }

    Optional<Long> read(Path file) {
        return files.read(file).flatMap(this::parse);
    }

    Optional<Long> parse(String text) {
        try {
            return Optional.of(Long.parseLong(text));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
