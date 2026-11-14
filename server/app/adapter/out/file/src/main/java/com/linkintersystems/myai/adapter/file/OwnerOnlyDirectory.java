package com.linkintersystems.myai.adapter.file;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Objects;

final class OwnerOnlyDirectory {

    private final Path directory;

    OwnerOnlyDirectory(Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    Path resolve(String fileName) {
        return directory.resolve(fileName);
    }

    void create() {
        try {
            if (!Files.isDirectory(directory)) {
                Files.createDirectories(directory, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create " + directory, e);
        }
    }

    FileAttribute<?> fileAttribute() {
        return PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"));
    }
}
