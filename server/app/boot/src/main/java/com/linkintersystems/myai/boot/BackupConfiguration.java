package com.linkintersystems.myai.boot;

import com.linkintersystems.myai.adapter.file.JsonBackupSettingsRepositoryPortImplementor;
import com.linkintersystems.myai.adapter.json.JacksonBackupCodecPortImplementor;
import com.linkintersystems.myai.application.backup.BackupPortImplementor;
import com.linkintersystems.myai.application.user.PasswordChange;
import com.linkintersystems.myai.port.in.backup.BackupPort;
import com.linkintersystems.myai.port.in.profile.SwitchLlmProfilePort;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import com.linkintersystems.myai.port.out.user.InitialPasswordPort;
import com.linkintersystems.myai.port.out.user.RememberedLoginRepositoryPort;
import com.linkintersystems.myai.port.out.user.UserRepositoryPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class BackupConfiguration {

    @Bean
    BackupPort backupPort(LlmServiceRepositoryPort services, SecretStorePort secrets, RouterSettingsRepositoryPort routing,
            UserRepositoryPort users, RememberedLoginRepositoryPort rememberedLogins, InitialPasswordPort initialPassword,
            ServiceProperties properties, ExternalServiceActivationRepositoryPort activations, LlmProfileRepositoryPort profiles,
            SwitchLlmProfilePort switcher) {
        return new BackupPortImplementor(services, secrets, routing, new JacksonBackupCodecPortImplementor(),
                new JsonBackupSettingsRepositoryPortImplementor(properties.dataDir()), users,
                new PasswordChange(rememberedLogins, initialPassword), activations, profiles, switcher);
    }
}
