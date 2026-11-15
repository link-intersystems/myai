package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.file.JsonRegistryCredentialStorePortImplementor;
import com.linkintersystems.myai.adapter.registry.HttpRegistryLoginPortImplementor;
import com.linkintersystems.myai.adapter.registry.PublicRegistryAddresses;
import com.linkintersystems.myai.application.registry.ManageRegistryCredentialsPortImplementor;
import com.linkintersystems.myai.port.in.registry.ManageRegistryCredentialsPort;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import com.linkintersystems.myai.port.out.registry.RegistryLoginPort;
import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class RegistryCredentialConfiguration {

    private static final Duration LOGIN_TIMEOUT = Duration.ofSeconds(10);

    @Bean
    RegistryCredentialStorePort registryCredentialStorePort(ServiceProperties properties) {
        return new JsonRegistryCredentialStorePortImplementor(properties.dataDir());
    }

    @Bean
    @ConditionalOnMissingBean(RegistryLoginPort.class)
    RegistryLoginPort registryLoginPort() {
        return new HttpRegistryLoginPortImplementor(new PublicRegistryAddresses(), LOGIN_TIMEOUT);
    }

    @Bean
    ManageRegistryCredentialsPort manageRegistryCredentialsPort(RegistryCredentialStorePort store, RegistryLoginPort login) {
        return new ManageRegistryCredentialsPortImplementor(store, login, Clock.systemUTC());
    }
}
