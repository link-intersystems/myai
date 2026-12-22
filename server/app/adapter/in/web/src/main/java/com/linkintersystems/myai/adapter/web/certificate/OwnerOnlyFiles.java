package com.linkintersystems.myai.adapter.web.certificate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Objects;

final class OwnerOnlyFiles {

    private final Path directory;

    OwnerOnlyFiles(Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    void write(Path file, byte[] content) throws IOException {
        createDirectory();
        Path written = isPosix() ? Files.createTempFile(directory, ".tmp-", "", ownerOnly("rw-------"))
                : Files.createTempFile(directory, ".tmp-", "");
        Files.write(written, content);
        Files.move(written, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private void createDirectory() throws IOException {
        if (Files.isDirectory(directory)) {
            return;
        }
        if (isPosix()) {
            Files.createDirectories(directory, ownerOnly("rwx------"));
        } else {
            Files.createDirectories(directory);
        }
    }

    private boolean isPosix() {
        return directory.getFileSystem().supportedFileAttributeViews().contains("posix");
    }

    private FileAttribute<?> ownerOnly(String permissions) {
        return PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString(permissions));
    }
}
