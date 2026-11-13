package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.plugin.ReadPluginAssetPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class WebAdapterConfiguration {

    @Bean
    ShellController shellController() {
        return new ShellController();
    }

    @Bean
    PluginAssetController pluginAssetController(ReadPluginAssetPort assets) {
        return new PluginAssetController(assets);
    }
}
