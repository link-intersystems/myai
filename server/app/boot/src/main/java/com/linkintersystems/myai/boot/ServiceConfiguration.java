package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.docker.DockerContainerRuntimePortImplementor;
import com.linkintersystems.myai.adapter.file.FileServiceTokenKeyPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonExternalServiceActivationRepositoryPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonLlmServiceBindingSettingsPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonLlmServiceRepositoryPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonLlmServiceRunStatePortImplementor;
import com.linkintersystems.myai.adapter.file.JsonSecretStorePortImplementor;
import com.linkintersystems.myai.adapter.http.JdkServiceHttpPortImplementor;
import com.linkintersystems.myai.adapter.http.JdkServiceReadinessPortImplementor;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.application.service.AuthenticateServicePortImplementor;
import com.linkintersystems.myai.application.service.CreateLlmServicePortImplementor;
import com.linkintersystems.myai.application.service.EditLlmServicePortImplementor;
import com.linkintersystems.myai.application.service.ExternalLlmServiceActivationPortImplementor;
import com.linkintersystems.myai.application.service.FollowLlmServiceLogsPortImplementor;
import com.linkintersystems.myai.application.service.ImageUpdates;
import com.linkintersystems.myai.application.service.InstalledModelNames;
import com.linkintersystems.myai.application.service.ListLlmServiceTypesPortImplementor;
import com.linkintersystems.myai.application.service.ListLlmServicesPortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceBindingPortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceLifecyclePortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceSuspensionPortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.application.service.PluginServiceEvents;
import com.linkintersystems.myai.application.service.ReadinessPolling;
import com.linkintersystems.myai.application.service.RemoveLlmServicePortImplementor;
import com.linkintersystems.myai.application.service.RouterClients;
import com.linkintersystems.myai.application.service.ServiceEvents;
import com.linkintersystems.myai.application.service.ServicePanelPortImplementor;
import com.linkintersystems.myai.application.service.ServiceStateChanges;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.AuthenticateServicePort;
import com.linkintersystems.myai.port.in.service.CreateLlmServicePort;
import com.linkintersystems.myai.port.in.service.EditLlmServicePort;
import com.linkintersystems.myai.port.in.service.FollowLlmServiceLogsPort;
import com.linkintersystems.myai.port.in.service.ListLlmServiceTypesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceBindingPort;
import com.linkintersystems.myai.port.in.service.LlmServiceSuspensionPort;
import com.linkintersystems.myai.port.in.service.RemoveLlmServicePort;
import com.linkintersystems.myai.port.in.service.ServicePanelPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.http.ServiceHttpPort;
import com.linkintersystems.myai.port.out.http.ServiceReadinessPort;
import com.linkintersystems.myai.port.out.image.ImageUpdateCheckRepositoryPort;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPort;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceBindingSettingsPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRunStatePort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties({ServiceProperties.class, DockerProperties.class})
public class ServiceConfiguration {

    private static final Duration READINESS_POLL_INTERVAL = Duration.ofSeconds(2);
    private static final int READINESS_POLL_ATTEMPTS = 900;

    @Bean
    LlmServiceTypes llmServiceTypes(PluginRegistry plugins) {
        return new LlmServiceTypes(plugins);
    }

    @Bean
    LlmServiceRepositoryPort llmServiceRepositoryPort(ServiceProperties properties) {
        return new JsonLlmServiceRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    LlmServiceRunStatePort llmServiceRunStatePort(ServiceProperties properties) {
        return new JsonLlmServiceRunStatePortImplementor(properties.dataDir());
    }

    @Bean
    ExternalServiceActivationRepositoryPort externalServiceActivationRepositoryPort(ServiceProperties properties) {
        return new JsonExternalServiceActivationRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    LlmServiceBindingSettingsPort llmServiceBindingSettingsPort(ServiceProperties properties) {
        return new JsonLlmServiceBindingSettingsPortImplementor(properties.dataDir());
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
    RouterClients routerClients(ServiceProperties properties) {
        return new RouterClients(new FileServiceTokenKeyPortImplementor(properties.dataDir()), properties.routerUrl());
    }

    @Bean
    AuthenticateServicePort authenticateServicePort(RouterClients routerClients, LlmServiceRepositoryPort repository) {
        return new AuthenticateServicePortImplementor(routerClients, repository);
    }

    @Bean
    ListLlmServicesPort listLlmServicesPort(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime, RouterClients routerClients,
            ServiceReadinessPort readiness, ImageUpdates imageUpdates, ExternalServiceActivationRepositoryPort activations) {
        return new ListLlmServicesPortImplementor(repository, types, devices, secrets, runtime, routerClients,
                readiness, imageUpdates, activations);
    }

    @Bean
    CreateLlmServicePort createLlmServicePort(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            LlmServiceTypes types, ServiceEvents events) {
        return new CreateLlmServicePortImplementor(repository, secrets, types, events);
    }

    @Bean
    EditLlmServicePort editLlmServicePort(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            LlmServiceTypes types, ListLlmDevicesPort devices, TemplateRenderingPort renderer,
            ContainerRuntimePort runtime, RouterClients routerClients, ServiceReadinessPort readiness, ImageUpdates imageUpdates,
            ExternalServiceActivationRepositoryPort activations, ServiceEvents events, InstalledModelNames installedModels) {
        return new EditLlmServicePortImplementor(repository, secrets, types, devices, renderer, runtime, routerClients,
                readiness, imageUpdates, activations, events, installedModels);
    }

    @Bean
    RemoveLlmServicePort removeLlmServicePort(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            ContainerRuntimePort runtime, LlmServiceRunStatePort runState, ImageUpdateCheckRepositoryPort imageUpdateChecks,
            ExternalServiceActivationRepositoryPort activations, LlmProfileRepositoryPort profiles, ServiceEvents events,
            ServiceStateChanges stateChanges) {
        return new RemoveLlmServicePortImplementor(repository, secrets, runtime, runState, imageUpdateChecks, activations,
                profiles, events, stateChanges);
    }

    @Bean
    ExternalLlmServiceActivationPortImplementor externalLlmServiceActivationPort(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ExternalServiceActivationRepositoryPort activations) {
        return new ExternalLlmServiceActivationPortImplementor(repository, types, activations);
    }

    @Bean
    @ConditionalOnMissingBean(ServiceReadinessPort.class)
    ServiceReadinessPort serviceReadinessPort() {
        return new JdkServiceReadinessPortImplementor(Duration.ofSeconds(1));
    }

    @Bean
    @ConditionalOnMissingBean(ServiceHttpPort.class)
    ServiceHttpPort serviceHttpPort() {
        return new JdkServiceHttpPortImplementor(Duration.ofSeconds(30));
    }

    @Bean
    ServicePanelPort servicePanelPort(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime, ServiceHttpPort http,
            TemplateRenderingPort renderer, RegistryCredentialStorePort registryCredentials, ServiceEvents events,
            InstalledModelNames installedModels) {
        return new ServicePanelPortImplementor(repository, types, devices, secrets, runtime, http, renderer, registryCredentials,
                events, installedModels);
    }

    @Bean
    LlmServiceLifecyclePortImplementor llmServiceLifecyclePort(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime, RouterClients routerClients,
            LlmServiceRunStatePort runState, RegistryCredentialStorePort registryCredentials, ServiceEvents events,
            ServiceStateChanges stateChanges) {
        return new LlmServiceLifecyclePortImplementor(repository, types, devices, secrets, runtime, routerClients,
                runState, registryCredentials, events, stateChanges);
    }

    @Bean(destroyMethod = "close")
    ExecutorService serviceEventDelivery() {
        return Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("service-events-", 0).factory());
    }

    @Bean
    ServiceEvents serviceEvents(LlmServiceTypes types, ListLlmDevicesPort devices, SecretStorePort secrets,
            ContainerRuntimePort runtime, ServiceHttpPort http, ServiceReadinessPort readiness, ExecutorService serviceEventDelivery) {
        return new PluginServiceEvents(types, devices, secrets, runtime, http, readiness,
                new ReadinessPolling(READINESS_POLL_INTERVAL, READINESS_POLL_ATTEMPTS), serviceEventDelivery);
    }

    @Bean
    LlmServiceBindingPort llmServiceBindingPort(LlmServiceBindingSettingsPort settings) {
        return new LlmServiceBindingPortImplementor(settings);
    }

    @Bean
    LlmServiceSuspensionPort llmServiceSuspensionPort(LlmServiceBindingSettingsPort settings,
            LlmServiceRunStatePort runState, LlmServiceRepositoryPort repository, LlmServiceLifecyclePortImplementor lifecycle,
            ContainerRuntimePort runtime) {
        return new LlmServiceSuspensionPortImplementor(settings, runState, repository, lifecycle, runtime);
    }

    @Bean
    LlmServicesBoundToMyai llmServicesBoundToMyai(LlmServiceSuspensionPort suspension, ServiceProperties properties) {
        return new LlmServicesBoundToMyai(suspension, properties.safeStart());
    }

    @Bean
    FollowLlmServiceLogsPort followLlmServiceLogsPort(LlmServiceRepositoryPort repository, ContainerRuntimePort runtime) {
        return new FollowLlmServiceLogsPortImplementor(repository, runtime);
    }
}
