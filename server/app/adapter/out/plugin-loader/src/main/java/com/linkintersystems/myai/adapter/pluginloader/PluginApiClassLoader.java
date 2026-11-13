package com.linkintersystems.myai.adapter.pluginloader;

import java.util.Objects;

final class PluginApiClassLoader extends ClassLoader {

    private static final String PLUGIN_API_PACKAGE = "com.linkintersystems.myai.plugin.api.";

    private final ClassLoader apiLoader;

    PluginApiClassLoader(ClassLoader apiLoader) {
        super("myai-plugin-api", ClassLoader.getPlatformClassLoader());
        this.apiLoader = Objects.requireNonNull(apiLoader, "apiLoader");
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (name.startsWith(PLUGIN_API_PACKAGE)) {
            return apiLoader.loadClass(name);
        }
        return super.loadClass(name, resolve);
    }
}
