package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.dashboard.ViewDashboardPort;
import com.linkintersystems.myai.port.in.plugin.ReadPluginAssetPort;
import com.linkintersystems.myai.port.in.router.ActivateRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.EditRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.ListRoutingStrategiesPort;
import com.linkintersystems.myai.port.in.router.RouteRequestPort;
import com.linkintersystems.myai.port.in.service.CreateLlmServicePort;
import com.linkintersystems.myai.port.in.service.EditLlmServicePort;
import com.linkintersystems.myai.port.in.service.FollowLlmServiceLogsPort;
import com.linkintersystems.myai.port.in.service.ListLlmServiceTypesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceLifecyclePort;
import com.linkintersystems.myai.port.in.service.RemoveLlmServicePort;
import com.linkintersystems.myai.port.in.service.ServicePanelPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class WebAdapterConfiguration {

    @Bean
    DashboardController dashboardController(ViewDashboardPort dashboard) {
        return new DashboardController(dashboard);
    }

    @Bean
    PluginAssetController pluginAssetController(ReadPluginAssetPort assets) {
        return new PluginAssetController(assets);
    }

    @Bean
    LlmServicesController llmServicesController(ListLlmServicesPort services, ListLlmServiceTypesPort types,
            CreateLlmServicePort create, EditLlmServicePort edit, RemoveLlmServicePort remove, ServicePanelPort panels) {
        return new LlmServicesController(services, types, create, edit, remove, panels);
    }

    @Bean
    ServicePanelController servicePanelController(ServicePanelPort panels) {
        return new ServicePanelController(panels);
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
    RouterController routerController(RouteRequestPort router) {
        return new RouterController(router);
    }

    @Bean
    RoutingPageController routingPageController(ListRoutingStrategiesPort strategies, ActivateRoutingStrategyPort activation,
            EditRoutingStrategyPort editing) {
        return new RoutingPageController(strategies, activation, editing);
    }

    @Bean
    CrossSiteRequestGuard crossSiteRequestGuard() {
        return new CrossSiteRequestGuard();
    }
}
