package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.pluginloader.BundledPluginsPortImplementor;
import com.linkintersystems.myai.adapter.pluginloader.PluginDirectoryPortImplementor;
import com.linkintersystems.myai.adapter.pluginloader.ServiceLoaderPluginClassLoadingPortImplementor;
import com.linkintersystems.myai.adapter.thymeleaf.ThymeleafTemplateRenderingPortImplementor;
import com.linkintersystems.myai.application.plugin.LoadPluginsPortImplementor;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.application.plugin.ReadPluginAssetPortImplementor;
import com.linkintersystems.myai.domain.plugin.PluginApiVersion;
import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import com.linkintersystems.myai.port.in.plugin.LoadPluginsPort;
import com.linkintersystems.myai.port.in.plugin.ReadPluginAssetPort;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(PluginProperties.class)
public class PluginConfiguration {

    @Bean
    PluginRegistry pluginRegistry() {
        return new PluginRegistry();
    }

    @Bean
    LoadPluginsPort loadPluginsPort(PluginProperties properties, PluginRegistry registry) {
        return new LoadPluginsPortImplementor(
                new BundledPluginsPortImplementor(properties.bundledDirectory()),
                new PluginDirectoryPortImplementor(properties.directory()),
                new ServiceLoaderPluginClassLoadingPortImplementor(MyaiPlugin.class.getClassLoader()),
                new PluginApiVersion(MyaiPlugin.API_VERSION),
                registry);
    }

    @Bean
    PluginLoadingInitializer pluginLoadingInitializer(LoadPluginsPort loadPlugins) {
        return new PluginLoadingInitializer(loadPlugins);
    }

    @Bean
    ReadPluginAssetPort readPluginAssetPort(PluginRegistry registry) {
        return new ReadPluginAssetPortImplementor(registry);
    }

    @Bean
    TemplateRenderingPort templateRenderingPort() {
        return new ThymeleafTemplateRenderingPortImplementor();
    }
}
