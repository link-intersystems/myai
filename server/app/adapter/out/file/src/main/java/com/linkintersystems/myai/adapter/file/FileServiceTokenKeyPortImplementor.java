package com.linkintersystems.myai.adapter.file;

import com.linkintersystems.myai.port.out.service.ServiceTokenKeyPort;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Objects;

public final class FileServiceTokenKeyPortImplementor implements ServiceTokenKeyPort {

    private static final String FILE_NAME = "service-token-key";

    private final OwnerOnlyDirectory directory;

    public FileServiceTokenKeyPortImplementor(Path dataDirectory) {
        this.directory = new OwnerOnlyDirectory(Objects.requireNonNull(dataDirectory, "dataDirectory").resolve("secrets"));
    }

    @Override
    public synchronized byte[] key() {
        Path file = directory.resolve(FILE_NAME);
        try {
            if (!Files.exists(file)) {
                directory.create();
                byte[] key = new byte[32];
                new SecureRandom().nextBytes(key);
                Files.createFile(file, directory.fileAttribute());
                Files.write(file, key);
            }
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        }
    }
}
