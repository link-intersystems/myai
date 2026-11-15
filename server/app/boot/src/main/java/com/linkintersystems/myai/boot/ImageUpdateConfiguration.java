package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.file.JsonImageUpdateCheckRepositoryPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonImageUpdateSettingsRepositoryPortImplementor;
import com.linkintersystems.myai.adapter.registry.HttpImageRegistryPortImplementor;
import com.linkintersystems.myai.adapter.registry.PublicRegistryAddresses;
import com.linkintersystems.myai.adapter.scheduler.ImageUpdateScheduler;
import com.linkintersystems.myai.application.service.BrowseImageVersionsPortImplementor;
import com.linkintersystems.myai.application.service.ImageUpdateCheckPortImplementor;
import com.linkintersystems.myai.application.service.ImageUpdateSettingsPortImplementor;
import com.linkintersystems.myai.application.service.ImageUpdates;
import com.linkintersystems.myai.application.service.LlmServiceTypes;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.image.BrowseImageVersionsPort;
import com.linkintersystems.myai.port.in.image.ImageUpdateCheckPort;
import com.linkintersystems.myai.port.in.image.ImageUpdateSettingsPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.image.ImageUpdateCheckRepositoryPort;
import com.linkintersystems.myai.port.out.image.ImageUpdateSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.registry.ImageRegistryPort;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ImageUpdateConfiguration {

    private static final Duration REGISTRY_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration CHECK_TICK = Duration.ofMinutes(1);

    @Bean
    @ConditionalOnMissingBean(ImageRegistryPort.class)
    ImageRegistryPort imageRegistryPort() {
        return new HttpImageRegistryPortImplementor(new PublicRegistryAddresses(), REGISTRY_TIMEOUT, Clock.systemUTC());
    }

    @Bean
    ImageUpdateCheckRepositoryPort imageUpdateCheckRepositoryPort(ServiceProperties properties) {
        return new JsonImageUpdateCheckRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    ImageUpdateSettingsRepositoryPort imageUpdateSettingsRepositoryPort(ServiceProperties properties) {
        return new JsonImageUpdateSettingsRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    ImageUpdates imageUpdates(ImageUpdateCheckRepositoryPort checks, ImageUpdateSettingsRepositoryPort settings,
            ContainerRuntimePort runtime) {
        return new ImageUpdates(checks, settings, runtime);
    }

    @Bean
    ImageUpdateSettingsPort imageUpdateSettingsPort(ImageUpdateSettingsRepositoryPort settings) {
        return new ImageUpdateSettingsPortImplementor(settings, Clock.systemUTC());
    }

    @Bean
    ImageUpdateCheckPort imageUpdateCheckPort(LlmServiceRepositoryPort repository, LlmServiceTypes types, SecretStorePort secrets,
            ListLlmDevicesPort devices, ImageRegistryPort registry, RegistryCredentialStorePort credentials,
            ImageUpdateCheckRepositoryPort checks,
            ImageUpdateSettingsRepositoryPort settings) {
        return new ImageUpdateCheckPortImplementor(repository, types, secrets, devices, registry, credentials, checks, settings, Clock.systemUTC());
    }

    @Bean
    BrowseImageVersionsPort browseImageVersionsPort(LlmServiceRepositoryPort repository, LlmServiceTypes types, SecretStorePort secrets,
            ListLlmDevicesPort devices, ImageRegistryPort registry, RegistryCredentialStorePort credentials,
            ImageUpdateCheckRepositoryPort checks,
            ImageUpdateSettingsRepositoryPort settings) {
        return new BrowseImageVersionsPortImplementor(repository, types, secrets, devices, registry, credentials, checks, settings, Clock.systemUTC());
    }

    @Bean(initMethod = "start", destroyMethod = "stop")
    ImageUpdateScheduler imageUpdateScheduler(ImageUpdateCheckPort checks) {
        return new ImageUpdateScheduler(checks, CHECK_TICK);
    }
}
