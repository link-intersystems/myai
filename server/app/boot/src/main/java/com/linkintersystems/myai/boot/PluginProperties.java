package com.linkintersystems.myai.boot;

import java.nio.file.Path;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("myai.plugins")
public record PluginProperties(@DefaultValue("plugins") Path directory,
        @DefaultValue("bundled-plugins") Path bundledDirectory) {

    public PluginProperties {
        Objects.requireNonNull(directory, "directory");
        Objects.requireNonNull(bundledDirectory, "bundledDirectory");
    }
}
