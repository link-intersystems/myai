package com.linkintersystems.myai.boot;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

final class BuiltPlugins {

    void copyTo(Path directory) throws IOException {
        Files.createDirectories(directory);
        try (Stream<Path> jars = Files.list(Path.of(System.getProperty("myai.test.bundled-plugins")))) {
            for (Path jar : jars.toList()) {
                Files.copy(jar, directory.resolve(jar.getFileName()));
            }
        }
    }
}
