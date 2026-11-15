package com.linkintersystems.myai.adapter.pluginloader;

import com.linkintersystems.myai.port.out.plugin.PluginArchive;
import com.linkintersystems.myai.port.out.plugin.PluginArchiveListing;
import com.linkintersystems.myai.port.out.plugin.PluginDirectoryPort;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;

public final class PluginDirectoryPortImplementor implements PluginDirectoryPort {

    private static final String INITIALIZED_MARKER = ".initialized";
    private static final String AUTOMATIC_UPDATE_FILE = ".automatic-update";

    private final Path directory;

    public PluginDirectoryPortImplementor(Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    @Override
    public boolean isInitialized() {
        return Files.exists(directory.resolve(INITIALIZED_MARKER));
    }

    @Override
    public void markInitialized() {
        write(() -> {
            Files.createDirectories(directory);
            Files.writeString(directory.resolve(INITIALIZED_MARKER), "");
        });
    }

    @Override
    public PluginArchiveListing installedPlugins() {
        return new JarDirectory(directory, new PluginArchiveReader()).list();
    }

    @Override
    public List<String> automaticUpdateEntries() {
        Path file = directory.resolve(AUTOMATIC_UPDATE_FILE);
        if (!Files.isRegularFile(file)) {
            return List.of();
        }
        try {
            return Files.readAllLines(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + file, e);
        }
    }

    @Override
    public void createAutomaticUpdateEntries(List<String> entries) {
        Path file = directory.resolve(AUTOMATIC_UPDATE_FILE);
        write(() -> {
            if (!Files.exists(file)) {
                Files.createDirectories(directory);
                Files.write(file, entries);
            }
        });
    }

    @Override
    public void install(PluginArchive bundled) {
        write(() -> copyIntoDirectory(bundled));
    }

    @Override
    public void replace(PluginArchive installed, PluginArchive bundled) {
        write(() -> {
            Path copy = copyIntoDirectory(bundled);
            if (!copy.equals(installed.file())) {
                Files.deleteIfExists(installed.file());
            }
        });
    }

    private Path copyIntoDirectory(PluginArchive archive) throws IOException {
        Files.createDirectories(directory);
        Path target = directory.resolve(fileNameOf(archive));
        Files.copy(archive.file(), target, StandardCopyOption.REPLACE_EXISTING);
        return target;
    }

    private String fileNameOf(PluginArchive archive) {
        return archive.descriptor().id() + "-" + archive.descriptor().version() + ".jar";
    }

    private void write(FileOperation operation) {
        try {
            operation.run();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot change plugin directory " + directory, e);
        }
    }

    private interface FileOperation {

        void run() throws IOException;
    }
}
