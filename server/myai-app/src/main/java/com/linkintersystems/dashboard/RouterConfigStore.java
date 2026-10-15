package com.linkintersystems.dashboard;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/** Keeps the router configuration as a JSON file in the app's data directory. */
@Service
public class RouterConfigStore {
    private static final String DEFAULTS = "/router-config-default.json";

    private final Path file;
    private final ObjectMapper mapper;

    public RouterConfigStore(@Value("${myai.data-dir:data}") Path dataDir, ObjectMapper mapper) {
        this.file = dataDir.resolve("router-config.json");
        this.mapper = mapper;
    }

    /** The saved configuration, or empty if none has been saved yet. */
    public synchronized Optional<RouterConfig> load() {
        if (!Files.exists(file)) return Optional.empty();
        try {
            return Optional.of(mapper.readValue(file.toFile(), RouterConfig.class));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        }
    }

    public synchronized void save(RouterConfig config) {
        try {
            Files.createDirectories(file.getParent());
            // Write next to the target and move, so a reader never sees a half-written file.
            var temp = Files.createTempFile(file.getParent(), "router-config", ".tmp");
            try {
                mapper.writerWithDefaultPrettyPrinter().writeValue(temp.toFile(), config);
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + file, e);
        }
    }

    public synchronized void delete() {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot delete " + file, e);
        }
    }

    /** The packaged starting point shown in the editor while nothing is saved. */
    public RouterConfig defaults() {
        try (var in = RouterConfigStore.class.getResourceAsStream(DEFAULTS)) {
            return mapper.readValue(in, RouterConfig.class);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + DEFAULTS, e);
        }
    }
}
