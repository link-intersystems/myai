package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.port.in.plugin.LoadPluginsPort;
import com.linkintersystems.myai.port.in.plugin.PluginLoadReport;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;

final class PluginLoadingInitializer implements SmartInitializingSingleton {

    private static final Logger LOG = LoggerFactory.getLogger(PluginLoadingInitializer.class);

    private final LoadPluginsPort loadPlugins;

    PluginLoadingInitializer(LoadPluginsPort loadPlugins) {
        this.loadPlugins = Objects.requireNonNull(loadPlugins, "loadPlugins");
    }

    @Override
    public void afterSingletonsInstantiated() {
        PluginLoadReport report = loadPlugins.loadPlugins();
        report.loaded().forEach(plugin -> LOG.info("Loaded plugin {} {}", plugin.id(), plugin.version()));
        report.rejected().forEach(plugin -> LOG.warn("Rejected plugin {}: {}", plugin.plugin(), plugin.reason()));
    }
}
