package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.file.JsonBackupSettingsRepositoryPortImplementor;
import com.linkintersystems.myai.adapter.json.JacksonBackupCodecPortImplementor;
import com.linkintersystems.myai.application.backup.BackupPortImplementor;
import com.linkintersystems.myai.port.in.backup.BackupPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class BackupConfiguration {

    @Bean
    BackupPort backupPort(LlmServiceRepositoryPort services, SecretStorePort secrets, RouterSettingsRepositoryPort routing,
            ServiceProperties properties) {
        return new BackupPortImplementor(services, secrets, routing, new JacksonBackupCodecPortImplementor(),
                new JsonBackupSettingsRepositoryPortImplementor(properties.dataDir()));
    }
}
