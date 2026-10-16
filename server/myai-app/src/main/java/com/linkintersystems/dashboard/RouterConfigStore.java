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
    private final Path stateFile;
    private final ObjectMapper mapper;

    public RouterConfigStore(@Value("${myai.data-dir:data}") Path dataDir, ObjectMapper mapper) {
        this.file = dataDir.resolve("router-config.json");
        this.stateFile = dataDir.resolve("router-state.json");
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
        write(file, config);
    }

    /** Whether the router classifies requests; true until it has been switched off. */
    public synchronized boolean isEnabled() {
        if (!Files.exists(stateFile)) return true;
        try {
            return !Boolean.FALSE.equals(mapper.readValue(stateFile.toFile(), RouterState.class).enabled());
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + stateFile, e);
        }
    }

    public synchronized void setEnabled(boolean enabled) {
        write(stateFile, new RouterState(enabled));
    }

    private void write(Path target, Object value) {
        try {
            Files.createDirectories(target.getParent());
            // Write next to the target and move, so a reader never sees a half-written file.
            var temp = Files.createTempFile(target.getParent(), "router", ".tmp");
            try {
                mapper.writerWithDefaultPrettyPrinter().writeValue(temp.toFile(), value);
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } finally {
                Files.deleteIfExists(temp);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write " + target, e);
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
