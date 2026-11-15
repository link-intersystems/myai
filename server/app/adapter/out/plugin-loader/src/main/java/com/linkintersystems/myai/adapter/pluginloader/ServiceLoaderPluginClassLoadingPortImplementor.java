package com.linkintersystems.myai.adapter.pluginloader;

import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import com.linkintersystems.myai.port.out.plugin.PluginArchive;
import com.linkintersystems.myai.port.out.plugin.PluginClassLoadingPort;
import com.linkintersystems.myai.port.out.plugin.PluginLoadingException;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.List;
import java.util.Objects;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;

public final class ServiceLoaderPluginClassLoadingPortImplementor implements PluginClassLoadingPort {

    private final ClassLoader apiLoader;

    public ServiceLoaderPluginClassLoadingPortImplementor(ClassLoader apiLoader) {
        this.apiLoader = Objects.requireNonNull(apiLoader, "apiLoader");
    }

    @Override
    public LoadedPlugin load(PluginArchive archive) {
        URLClassLoader pluginLoader = classLoaderFor(archive);
        try {
            MyaiPlugin plugin = singlePluginOf(archive, pluginLoader);
            return new LoadedPlugin(archive.descriptor(), plugin, new ClassLoaderPluginResources(pluginLoader));
        } catch (ServiceConfigurationError e) {
            throw closedAfter(pluginLoader, new PluginLoadingException("cannot instantiate plugin: " + e.getMessage(), e));
        } catch (PluginLoadingException e) {
            throw closedAfter(pluginLoader, e);
        }
    }

    private URLClassLoader classLoaderFor(PluginArchive archive) {
        String name = "myai-plugin-" + archive.descriptor().id();
        return new URLClassLoader(name, new URL[] {urlOf(archive)}, new PluginApiClassLoader(apiLoader));
    }

    private URL urlOf(PluginArchive archive) {
        try {
            return archive.file().toUri().toURL();
        } catch (MalformedURLException e) {
            throw new PluginLoadingException("invalid plugin location " + archive.file(), e);
        }
    }

    private MyaiPlugin singlePluginOf(PluginArchive archive, URLClassLoader pluginLoader) {
        List<MyaiPlugin> plugins = ServiceLoader.load(MyaiPlugin.class, pluginLoader).stream()
                .filter(provider -> provider.type().getClassLoader() == pluginLoader)
                .map(ServiceLoader.Provider::get)
                .toList();
        if (plugins.size() != 1) {
            throw new PluginLoadingException(archive.file().getFileName() + " must provide exactly one "
                    + MyaiPlugin.class.getSimpleName() + ", but provides " + plugins.size());
        }
        return plugins.getFirst();
    }

    private PluginLoadingException closedAfter(URLClassLoader pluginLoader, PluginLoadingException failure) {
        try {
            pluginLoader.close();
        } catch (IOException e) {
            failure.addSuppressed(e);
        }
        return failure;
    }
}
