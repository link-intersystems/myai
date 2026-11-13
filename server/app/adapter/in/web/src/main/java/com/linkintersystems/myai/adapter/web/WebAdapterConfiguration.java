package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.plugin.ReadPluginAssetPort;
import com.linkintersystems.myai.port.in.service.CreateLlmServicePort;
import com.linkintersystems.myai.port.in.service.EditLlmServicePort;
import com.linkintersystems.myai.port.in.service.FollowLlmServiceLogsPort;
import com.linkintersystems.myai.port.in.service.ListLlmServiceTypesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceLifecyclePort;
import com.linkintersystems.myai.port.in.service.RemoveLlmServicePort;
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

    @Bean
    LlmServicesController llmServicesController(ListLlmServicesPort services, ListLlmServiceTypesPort types,
            CreateLlmServicePort create, EditLlmServicePort edit, RemoveLlmServicePort remove) {
        return new LlmServicesController(services, types, create, edit, remove);
    }

    @Bean
    LlmServiceLifecycleController llmServiceLifecycleController(LlmServiceLifecyclePort lifecycle,
            EditLlmServicePort edit) {
        return new LlmServiceLifecycleController(lifecycle, edit);
    }

    @Bean
    LlmServiceLogsController llmServiceLogsController(FollowLlmServiceLogsPort logs) {
        return new LlmServiceLogsController(logs);
    }

    @Bean
    CrossSiteRequestGuard crossSiteRequestGuard() {
        return new CrossSiteRequestGuard();
    }
}
