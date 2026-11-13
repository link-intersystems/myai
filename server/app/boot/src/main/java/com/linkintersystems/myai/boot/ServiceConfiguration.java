package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.docker.DockerContainerRuntimePortImplementor;
import com.linkintersystems.myai.adapter.file.JsonLlmServiceRepositoryPortImplementor;
import com.linkintersystems.myai.adapter.http.JdkServiceHttpPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonSecretStorePortImplementor;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.application.service.CreateLlmServicePortImplementor;
import com.linkintersystems.myai.application.service.EditLlmServicePortImplementor;
import com.linkintersystems.myai.application.service.FollowLlmServiceLogsPortImplementor;
import com.linkintersystems.myai.application.service.ListLlmServiceTypesPortImplementor;
import com.linkintersystems.myai.application.service.ListLlmServicesPortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceLifecyclePortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.application.service.RemoveLlmServicePortImplementor;
import com.linkintersystems.myai.application.service.ServicePanelPortImplementor;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.CreateLlmServicePort;
import com.linkintersystems.myai.port.in.service.EditLlmServicePort;
import com.linkintersystems.myai.port.in.service.FollowLlmServiceLogsPort;
import com.linkintersystems.myai.port.in.service.ListLlmServiceTypesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceLifecyclePort;
import com.linkintersystems.myai.port.in.service.RemoveLlmServicePort;
import com.linkintersystems.myai.port.in.service.ServicePanelPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.http.ServiceHttpPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({ServiceProperties.class, DockerProperties.class})
public class ServiceConfiguration {

    @Bean
    LlmServiceTypes llmServiceTypes(PluginRegistry plugins) {
        return new LlmServiceTypes(plugins);
    }

    @Bean
    LlmServiceRepositoryPort llmServiceRepositoryPort(ServiceProperties properties) {
        return new JsonLlmServiceRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    SecretStorePort secretStorePort(ServiceProperties properties) {
        return new JsonSecretStorePortImplementor(properties.dataDir());
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(ContainerRuntimePort.class)
    DockerContainerRuntimePortImplementor containerRuntimePort(DockerProperties properties) {
        return new DockerContainerRuntimePortImplementor(properties.host(), properties.network(),
                properties.deviceGroups());
    }

    @Bean
    ListLlmServiceTypesPort listLlmServiceTypesPort(LlmServiceTypes types) {
        return new ListLlmServiceTypesPortImplementor(types);
    }

    @Bean
    ListLlmServicesPort listLlmServicesPort(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime) {
        return new ListLlmServicesPortImplementor(repository, types, devices, secrets, runtime);
    }

    @Bean
    CreateLlmServicePort createLlmServicePort(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            LlmServiceTypes types) {
        return new CreateLlmServicePortImplementor(repository, secrets, types);
    }

    @Bean
    EditLlmServicePort editLlmServicePort(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            LlmServiceTypes types, ListLlmDevicesPort devices, TemplateRenderingPort renderer,
            ContainerRuntimePort runtime) {
        return new EditLlmServicePortImplementor(repository, secrets, types, devices, renderer, runtime);
    }

    @Bean
    RemoveLlmServicePort removeLlmServicePort(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            ContainerRuntimePort runtime) {
        return new RemoveLlmServicePortImplementor(repository, secrets, runtime);
    }

    @Bean
    @ConditionalOnMissingBean(ServiceHttpPort.class)
    ServiceHttpPort serviceHttpPort() {
        return new JdkServiceHttpPortImplementor(Duration.ofSeconds(30));
    }

    @Bean
    ServicePanelPort servicePanelPort(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime, ServiceHttpPort http,
            TemplateRenderingPort renderer) {
        return new ServicePanelPortImplementor(repository, types, devices, secrets, runtime, http, renderer);
    }

    @Bean
    LlmServiceLifecyclePort llmServiceLifecyclePort(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime) {
        return new LlmServiceLifecyclePortImplementor(repository, types, devices, secrets, runtime);
    }

    @Bean
    FollowLlmServiceLogsPort followLlmServiceLogsPort(LlmServiceRepositoryPort repository, ContainerRuntimePort runtime) {
        return new FollowLlmServiceLogsPortImplementor(repository, runtime);
    }
}
