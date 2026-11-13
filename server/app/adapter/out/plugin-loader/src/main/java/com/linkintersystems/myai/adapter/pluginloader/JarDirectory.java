package com.linkintersystems.myai.adapter.pluginloader;

import com.linkintersystems.myai.port.out.plugin.PluginArchive;
import com.linkintersystems.myai.port.out.plugin.PluginArchiveListing;
import com.linkintersystems.myai.port.out.plugin.UnreadablePluginArchive;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

final class JarDirectory {

    private final Path directory;
    private final PluginArchiveReader reader;

    JarDirectory(Path directory, PluginArchiveReader reader) {
        this.directory = Objects.requireNonNull(directory, "directory");
        this.reader = Objects.requireNonNull(reader, "reader");
    }

    PluginArchiveListing list() {
        List<PluginArchive> archives = new ArrayList<>();
        List<UnreadablePluginArchive> unreadable = new ArrayList<>();
        for (Path file : jarFiles()) {
            try {
                archives.add(reader.read(file));
            } catch (IOException | IllegalArgumentException e) {
                unreadable.add(new UnreadablePluginArchive(file, e.getMessage()));
            }
        }
        return new PluginArchiveListing(archives, unreadable);
    }

    private List<Path> jarFiles() {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(file -> file.getFileName().toString().endsWith(".jar"))
                    .filter(Files::isRegularFile)
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot list plugin directory " + directory, e);
        }
    }
}
