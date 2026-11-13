package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.file.JsonLlmServiceRepositoryPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonSecretStorePortImplementor;
import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.application.service.CreateLlmServicePortImplementor;
import com.linkintersystems.myai.application.service.EditLlmServicePortImplementor;
import com.linkintersystems.myai.application.service.ListLlmServiceTypesPortImplementor;
import com.linkintersystems.myai.application.service.ListLlmServicesPortImplementor;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.application.service.RemoveLlmServicePortImplementor;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.CreateLlmServicePort;
import com.linkintersystems.myai.port.in.service.EditLlmServicePort;
import com.linkintersystems.myai.port.in.service.ListLlmServiceTypesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.RemoveLlmServicePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import com.linkintersystems.myai.port.out.template.TemplateRenderingPort;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ServiceProperties.class)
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

    @Bean
    ListLlmServiceTypesPort listLlmServiceTypesPort(LlmServiceTypes types) {
        return new ListLlmServiceTypesPortImplementor(types);
    }

    @Bean
    ListLlmServicesPort listLlmServicesPort(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices) {
        return new ListLlmServicesPortImplementor(repository, types, devices);
    }

    @Bean
    CreateLlmServicePort createLlmServicePort(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            LlmServiceTypes types) {
        return new CreateLlmServicePortImplementor(repository, secrets, types);
    }

    @Bean
    EditLlmServicePort editLlmServicePort(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            LlmServiceTypes types, ListLlmDevicesPort devices, TemplateRenderingPort renderer) {
        return new EditLlmServicePortImplementor(repository, secrets, types, devices, renderer);
    }

    @Bean
    RemoveLlmServicePort removeLlmServicePort(LlmServiceRepositoryPort repository, SecretStorePort secrets) {
        return new RemoveLlmServicePortImplementor(repository, secrets);
    }
}
