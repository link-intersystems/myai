package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.docker.DockerContainerFilesPortImplementor;
import com.linkintersystems.myai.adapter.file.JsonContainerFilesSettingsRepositoryPortImplementor;
import com.linkintersystems.myai.application.containerfile.BrowseContainerFilesPortImplementor;
import com.linkintersystems.myai.application.containerfile.ContainerFilesSettingsPortImplementor;
import com.linkintersystems.myai.application.containerfile.DownloadContainerFilePortImplementor;
import com.linkintersystems.myai.port.in.containerfile.BrowseContainerFilesPort;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesSettingsPort;
import com.linkintersystems.myai.port.in.containerfile.DownloadContainerFilePort;
import com.linkintersystems.myai.port.out.container.ContainerFilesPort;
import com.linkintersystems.myai.port.out.container.ContainerFilesSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class ContainerFilesConfiguration {

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean(ContainerFilesPort.class)
    DockerContainerFilesPortImplementor containerFilesPort(DockerProperties properties) {
        return new DockerContainerFilesPortImplementor(properties.host());
    }

    @Bean
    ContainerFilesSettingsRepositoryPort containerFilesSettingsRepositoryPort(ServiceProperties properties) {
        return new JsonContainerFilesSettingsRepositoryPortImplementor(properties.dataDir());
    }

    @Bean
    BrowseContainerFilesPort browseContainerFilesPort(LlmServiceRepositoryPort repository, ContainerRuntimePort runtime,
            ContainerFilesPort files, ContainerFilesSettingsRepositoryPort settings) {
        return new BrowseContainerFilesPortImplementor(repository, runtime, files, settings);
    }

    @Bean
    DownloadContainerFilePort downloadContainerFilePort(LlmServiceRepositoryPort repository, ContainerRuntimePort runtime,
            ContainerFilesPort files, ContainerFilesSettingsRepositoryPort settings) {
        return new DownloadContainerFilePortImplementor(repository, runtime, files, settings);
    }

    @Bean
    ContainerFilesSettingsPort containerFilesSettingsPort(ContainerFilesSettingsRepositoryPort settings) {
        return new ContainerFilesSettingsPortImplementor(settings);
    }
}
