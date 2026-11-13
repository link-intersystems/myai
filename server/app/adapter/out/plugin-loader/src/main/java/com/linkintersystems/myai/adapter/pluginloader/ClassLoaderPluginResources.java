package com.linkintersystems.myai.adapter.pluginloader;

import com.linkintersystems.myai.domain.plugin.PluginResourcePath;
import com.linkintersystems.myai.port.out.plugin.PluginResources;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.Objects;
import java.util.Optional;

final class ClassLoaderPluginResources implements PluginResources {

    private final URLClassLoader pluginLoader;

    ClassLoaderPluginResources(URLClassLoader pluginLoader) {
        this.pluginLoader = Objects.requireNonNull(pluginLoader, "pluginLoader");
    }

    @Override
    public Optional<byte[]> read(PluginResourcePath path) {
        return Optional.ofNullable(pluginLoader.findResource(path.value())).map(this::contentOf);
    }

    private byte[] contentOf(URL resource) {
        try (InputStream content = resource.openStream()) {
            return content.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read plugin resource " + resource, e);
        }
    }
}
