package com.linkintersystems.myai.adapter.file;

import com.linkintersystems.myai.port.out.user.InitialPasswordPort;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

public final class FileInitialPasswordPortImplementor implements InitialPasswordPort {

    static final String FILE_NAME = "initial-admin-password";

    private final OwnerOnlyDirectory directory;

    public FileInitialPasswordPortImplementor(Path dataDirectory) {
        this.directory = new OwnerOnlyDirectory(Objects.requireNonNull(dataDirectory, "dataDirectory").resolve("secrets"));
    }

    @Override
    public synchronized void publish(String password) {
        Objects.requireNonNull(password, "password");
        directory.create();
        Path file = directory.resolve(FILE_NAME);
        try {
            Files.deleteIfExists(file);
            Files.createFile(file, directory.fileAttribute());
            Files.writeString(file, password + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + file, e);
        }
    }

    @Override
    public synchronized void withdraw() {
        Path file = directory.resolve(FILE_NAME);
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot delete " + file, e);
        }
    }
}
