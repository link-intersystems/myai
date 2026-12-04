package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.file.JsonRouterSettingsRepositoryPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonWebInterfaceSettingsPortImplementor;
import com.linkintersystems.myai.adapter.http.JdkForwardingPortImplementor;
import com.linkintersystems.myai.adapter.json.JacksonInferenceJsonPortImplementor;
import com.linkintersystems.myai.adapter.json.JacksonTokenUsagePortImplementor;
import com.linkintersystems.myai.adapter.translation.JacksonApiTranslationPortImplementor;
import com.linkintersystems.myai.application.audit.AuditRecorder;
import com.linkintersystems.myai.application.audit.AuditingRouteRequestPort;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.application.plugin.ServiceDirectory;
import com.linkintersystems.myai.application.router.ActivateRoutingStrategyPortImplementor;
import com.linkintersystems.myai.application.router.CreateRoutingStrategyPortImplementor;
import com.linkintersystems.myai.application.router.EditRoutingStrategyPortImplementor;
import com.linkintersystems.myai.application.router.ListRoutingStrategiesPortImplementor;
import com.linkintersystems.myai.application.router.RemoveRoutingStrategyPortImplementor;
import com.linkintersystems.myai.application.router.RouteRequestPortImplementor;
import com.linkintersystems.myai.application.router.RoutingStrategyTypes;
import com.linkintersystems.myai.application.service.EndpointServiceDirectory;
import com.linkintersystems.myai.application.service.ForwardWebInterfacePortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.application.service.ServiceEndpoints;
import com.linkintersystems.myai.application.service.WebInterfaceFramingPortImplementor;
import com.linkintersystems.myai.application.throughput.MeteringRouteRequestPort;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.throughput.ThroughputHistory;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.router.CreateRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.EditRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.ListRoutingStrategiesPort;
import com.linkintersystems.myai.port.in.router.RemoveRoutingStrategyPort;
import com.linkintersystems.myai.port.in.router.RouteRequestPort;
import com.linkintersystems.myai.port.in.service.ForwardWebInterfacePort;
import com.linkintersystems.myai.port.in.service.WebInterfaceFramingPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.http.ServiceHttpPort;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPort;
import com.linkintersystems.myai.port.out.router.ForwardingPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import com.linkintersystems.myai.port.out.throughput.ThroughputSettingsRepositoryPort;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RouterConfiguration {

    @Bean
    RoutingStrategyTypes routingStrategyTypes(PluginRegistry plugins) {
        return new RoutingStrategyTypes(plugins);
    }

    @Bean
    RouterSettingsRepositoryPort routerSettingsRepositoryPort(ServiceProperties properties) {
        return new JsonRouterSettingsRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    ServiceEndpoints serviceEndpoints(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime,
            ExternalServiceActivationRepositoryPort activations) {
        return new ServiceEndpoints(repository, types, devices, secrets, runtime, activations);
    }

    @Bean
    @ConditionalOnMissingBean(ForwardingPort.class)
    ForwardingPort forwardingPort() {
        return new JdkForwardingPortImplementor();
    }

    @Bean
    ForwardWebInterfacePort forwardWebInterfacePort(ServiceEndpoints endpoints, ForwardingPort forwarding) {
        return new ForwardWebInterfacePortImplementor(endpoints, forwarding);
    }

    @Bean
    WebInterfaceFramingPort webInterfaceFramingPort(ServiceProperties properties) {
        return new WebInterfaceFramingPortImplementor(new JsonWebInterfaceSettingsPortImplementor(properties.dataDir()));
    }

    @Bean
    ServiceDirectory serviceDirectory(ServiceEndpoints endpoints, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ServiceHttpPort http) {
        return new EndpointServiceDirectory(endpoints, types, devices, secrets, http);
    }

    @Bean
    RouteRequestPort routeRequestPort(RouterSettingsRepositoryPort settings, RoutingStrategyTypes strategies,
            ServiceEndpoints endpoints, ServiceDirectory directory, ForwardingPort forwarding, AuditRecorder auditRecorder,
            ThroughputSettingsRepositoryPort throughputSettings, ThroughputHistory throughput) {
        RouteRequestPort router = new RouteRequestPortImplementor(settings, strategies, endpoints, directory,
                new JacksonInferenceJsonPortImplementor(), new JacksonApiTranslationPortImplementor(Clock.systemUTC()),
                forwarding);
        RouteRequestPort metered = new MeteringRouteRequestPort(router,
                routedService -> endpoints.serviceAt(routedService).map(LlmService::id), throughputSettings,
                new JacksonTokenUsagePortImplementor(), throughput, Clock.systemUTC());
        return new AuditingRouteRequestPort(metered, auditRecorder, Clock.systemUTC());
    }

    @Bean
    EditRoutingStrategyPort editRoutingStrategyPort(RoutingStrategyTypes strategies, RouterSettingsRepositoryPort settings,
            TemplateRenderingPort renderer, ServiceDirectory directory) {
        return new EditRoutingStrategyPortImplementor(strategies, settings, renderer, directory);
    }

    @Bean
    ListRoutingStrategiesPort listRoutingStrategiesPort(RoutingStrategyTypes strategies,
            RouterSettingsRepositoryPort settings) {
        return new ListRoutingStrategiesPortImplementor(strategies, settings);
    }

    @Bean
    CreateRoutingStrategyPort createRoutingStrategyPort(RoutingStrategyTypes strategies,
            RouterSettingsRepositoryPort settings) {
        return new CreateRoutingStrategyPortImplementor(strategies, settings);
    }

    @Bean
    RemoveRoutingStrategyPort removeRoutingStrategyPort(RouterSettingsRepositoryPort settings,
            LlmProfileRepositoryPort profiles) {
        return new RemoveRoutingStrategyPortImplementor(settings, profiles);
    }

    @Bean
    ActivateRoutingStrategyPortImplementor activateRoutingStrategyPort(RoutingStrategyTypes strategies,
            RouterSettingsRepositoryPort settings) {
        return new ActivateRoutingStrategyPortImplementor(strategies, settings);
    }
}
